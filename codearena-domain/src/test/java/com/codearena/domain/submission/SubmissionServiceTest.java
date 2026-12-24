package com.codearena.domain.submission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.contracts.audit.AuditAction;
import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.problem.ComparisonPolicy;
import com.codearena.contracts.problem.Difficulty;
import com.codearena.contracts.problem.TestCaseVisibility;
import com.codearena.contracts.submission.ProgrammingLanguage;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.contracts.submission.TestCaseVerdict;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.RateLimitExceededException;
import com.codearena.domain.exception.SubmissionStateException;
import com.codearena.domain.exception.UnsafeCodeSubmissionException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.TestCase;
import com.codearena.domain.submission.SubmissionTestFakes.EmptyQualityRuleRepository;
import com.codearena.domain.submission.SubmissionTestFakes.FixedClock;
import com.codearena.domain.submission.SubmissionTestFakes.InMemoryProblemLookup;
import com.codearena.domain.submission.SubmissionTestFakes.InMemorySubmissionQualityRepository;
import com.codearena.domain.submission.SubmissionTestFakes.InMemorySubmissionRepository;
import com.codearena.domain.submission.SubmissionTestFakes.InMemoryTestCaseLookup;
import com.codearena.domain.submission.SubmissionTestFakes.NoOpQualityAnalyzer;
import com.codearena.domain.submission.SubmissionTestFakes.RecordingAuditLog;
import com.codearena.domain.submission.SubmissionTestFakes.RecordingDispatcher;
import com.codearena.domain.submission.SubmissionTestFakes.StubExecutionPort;
import com.codearena.domain.submission.SubmissionTestFakes.ToggleRateLimiter;
import com.codearena.domain.submission.SubmissionTestFakes.ToggleSecurityScanner;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SubmissionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");
    private static final RequestContext CTX = new RequestContext("127.0.0.1");
    private static final String SOURCE =
            "public class Solution { public static void main(String[] args) {} }";
    private static final AuthenticatedActor LEARNER_A =
            new AuthenticatedActor(1L, "alice", UserRole.LEARNER);
    private static final AuthenticatedActor LEARNER_B =
            new AuthenticatedActor(2L, "bob", UserRole.LEARNER);
    private static final AuthenticatedActor ADMIN =
            new AuthenticatedActor(9L, "admin", UserRole.ADMIN);

    private InMemorySubmissionRepository submissions;
    private InMemoryTestCaseLookup testCases;
    private ToggleRateLimiter rateLimiter;
    private ToggleSecurityScanner scanner;
    private RecordingDispatcher dispatcher;
    private RecordingAuditLog auditLog;
    private StubExecutionPort executionPort;
    private SubmissionService submissionService;
    private SubmissionEvaluationService evaluationService;

    @BeforeEach
    void setUp() {
        submissions = new InMemorySubmissionRepository();
        InMemoryProblemLookup problems = new InMemoryProblemLookup();
        testCases = new InMemoryTestCaseLookup();
        rateLimiter = new ToggleRateLimiter();
        scanner = new ToggleSecurityScanner();
        dispatcher = new RecordingDispatcher();
        auditLog = new RecordingAuditLog();
        executionPort = new StubExecutionPort();
        seedProblemAndCases(problems);
        initServices(problems);
    }

    private void initServices(InMemoryProblemLookup problems) {
        SubmissionDependencies deps =
                new SubmissionDependencies(
                        submissions,
                        problems,
                        testCases,
                        scanner,
                        dispatcher,
                        rateLimiter,
                        auditLog,
                        new FixedClock(NOW),
                        new SubmissionValidationPolicy());
        submissionService = new SubmissionService(deps);
        initEvaluationService(problems);
    }

    private void initEvaluationService(InMemoryProblemLookup problems) {
        evaluationService =
                new SubmissionEvaluationService(
                        new SubmissionEvaluationDependencies(
                                submissions,
                                problems,
                                testCases,
                                executionPort,
                                new NoOpQualityAnalyzer(),
                                new EmptyQualityRuleRepository(),
                                new InMemorySubmissionQualityRepository(),
                                (submission, problem) -> {},
                                new FixedClock(NOW)));
    }

    @Test
    void queuesAuditsAndDispatchesValidSubmission() {
        // Given
        SubmitCodeCommand cmd =
                new SubmitCodeCommand(100L, ProgrammingLanguage.JAVA, "Solution.java", SOURCE);

        // When
        Submission saved = submissionService.submit(cmd, LEARNER_A, CTX);

        // Then
        assertThat(saved.status()).isEqualTo(SubmissionStatus.QUEUED);
        assertThat(dispatcher.dispatchedIds()).containsExactly(saved.id());
        assertThat(auditLog.all())
                .extracting(e -> e.action())
                .containsExactly(AuditAction.SUBMISSION_CREATED);
    }

    @Test
    void blocksRateLimitedAndUnsafeSubmissions() {
        // Given
        SubmitCodeCommand cmd =
                new SubmitCodeCommand(100L, ProgrammingLanguage.JAVA, "Solution.java", SOURCE);
        rateLimiter.setBlocked(true);

        // When / Then
        assertThatThrownBy(() -> submissionService.submit(cmd, LEARNER_A, CTX))
                .isInstanceOf(RateLimitExceededException.class);
        rateLimiter.setBlocked(false);
        scanner.setReject(true);
        assertThatThrownBy(() -> submissionService.submit(cmd, LEARNER_A, CTX))
                .isInstanceOf(UnsafeCodeSubmissionException.class);
    }

    @Test
    void enforcesOwnershipAndRedactsHiddenAndEdgeCasesForLearner() {
        // Given
        Submission saved = submitAndEvaluateAccepted();

        // When
        SubmissionResultView ownerView =
                submissionService.getSubmissionResult(saved.id(), LEARNER_A);
        SubmissionResultView adminView = submissionService.getSubmissionResult(saved.id(), ADMIN);

        // Then
        assertThatThrownBy(() -> submissionService.getSubmission(saved.id(), LEARNER_B))
                .isInstanceOf(AccessDeniedDomainException.class);
        assertThat(ownerView.testCaseResults().getFirst().input()).contains("sample-in");
        assertThat(ownerView.testCaseResults().getLast().input()).isEmpty();
        assertThat(ownerView.testCaseResults().getLast().expectedOutput()).isEmpty();
        assertThat(ownerView.testCaseResults().getLast().actualOutput()).isEmpty();
        assertThat(adminView.testCaseResults().getLast().input()).contains("hidden-in");
    }

    @Test
    void rejectsInvalidStateTransitions() {
        // Given
        SubmitCodeCommand cmd =
                new SubmitCodeCommand(100L, ProgrammingLanguage.JAVA, "Solution.java", SOURCE);
        Submission queued = submissionService.submit(cmd, LEARNER_A, CTX);

        // When / Then
        assertThatThrownBy(queued::markRunning).isInstanceOf(SubmissionStateException.class);
        Submission compiling = queued.markCompiling();
        assertThatThrownBy(compiling::markCompiling).isInstanceOf(SubmissionStateException.class);
    }

    private Submission submitAndEvaluateAccepted() {
        SubmitCodeCommand cmd =
                new SubmitCodeCommand(100L, ProgrammingLanguage.JAVA, "Solution.java", SOURCE);
        Submission saved = submissionService.submit(cmd, LEARNER_A, CTX);
        List<TestCaseExecutionResult> outcomes =
                List.of(
                        new TestCaseExecutionResult(
                                1L, TestCaseVerdict.PASSED, 10, 0, Optional.of("sample-out")),
                        new TestCaseExecutionResult(
                                2L, TestCaseVerdict.PASSED, 12, 0, Optional.of("hidden-out")));
        executionPort.setNextOutcome(
                new ExecutionOutcome(
                        SubmissionStatus.ACCEPTED, 2, 2, 12, 0, Optional.empty(), outcomes));
        evaluationService.evaluate(saved.id());
        return saved;
    }

    private void seedProblemAndCases(InMemoryProblemLookup problems) {
        problems.put(sampleProblem());
        testCases.add(
                new TestCase(
                        1L, 100L, TestCaseVisibility.SAMPLE, "sample-in", "sample-out", 1, true));
        testCases.add(
                new TestCase(
                        2L, 100L, TestCaseVisibility.HIDDEN, "hidden-in", "hidden-out", 2, true));
    }

    private Problem sampleProblem() {
        return new Problem(
                100L,
                "sample-prob",
                "Sample Problem",
                Difficulty.EASY,
                1000,
                "desc",
                List.of("1 <= n <= 10"),
                SOURCE,
                2000,
                262_144,
                ComparisonPolicy.TRIMMED_LINES,
                true,
                Optional.empty(),
                List.of(),
                NOW,
                NOW,
                Optional.empty());
    }
}
