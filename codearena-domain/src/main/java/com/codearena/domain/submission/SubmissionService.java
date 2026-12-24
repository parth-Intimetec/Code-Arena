package com.codearena.domain.submission;

import com.codearena.contracts.audit.AuditAction;
import com.codearena.contracts.submission.ProgrammingLanguage;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.domain.audit.AuditEvent;
import com.codearena.domain.audit.AuditEvent.AuditRecordContext;
import com.codearena.domain.audit.AuditEvent.Target;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.DomainValidationException;
import com.codearena.domain.exception.RateLimitExceededException;
import com.codearena.domain.exception.ResourceNotFoundException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.TestCase;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

public class SubmissionService {

    private final SubmissionDependencies deps;

    public SubmissionService(SubmissionDependencies deps) {
        this.deps = deps;
    }

    public Submission submit(
            SubmitCodeCommand command, AuthenticatedActor actor, RequestContext context) {
        deps.rateLimiter().assertAllowed(actor.userId());
        validateLanguage(command.language());
        String fileName = deps.validationPolicy().validateFileName(command.fileName());
        String sourceCode = deps.validationPolicy().validateSourceCode(command.sourceCode());
        deps.securityScanner().scanOrThrow(sourceCode);
        Problem problem = requireActiveProblem(command.problemId());
        Submission saved =
                deps.submissionRepository()
                        .save(newQueuedSubmission(actor, problem, fileName, sourceCode));
        recordSubmissionAudit(actor, saved, context);
        dispatchOrFail(saved);
        return saved;
    }

    public PageSlice<SubmissionSummaryView> listOwnSubmissions(
            AuthenticatedActor actor, PageRequest pageRequest) {
        PageSlice<Submission> slice =
                deps.submissionRepository().findByUserId(actor.userId(), pageRequest);
        List<SubmissionSummaryView> items =
                slice.items().stream().map(this::toSummaryView).toList();
        return new PageSlice<>(
                items, slice.page(), slice.size(), slice.totalElements(), slice.totalPages());
    }

    public SubmissionSummaryView getSubmission(long submissionId, AuthenticatedActor actor) {
        Submission submission = requireOwnedOrAdmin(submissionId, actor);
        return toSummaryView(submission);
    }

    public SubmissionResultView getSubmissionResult(long submissionId, AuthenticatedActor actor) {
        Submission submission = requireOwnedOrAdmin(submissionId, actor);
        List<SubmissionTestResult> rawResults =
                deps.submissionRepository().findTestResultsBySubmissionId(submissionId);
        Map<Long, TestCase> caseById =
                deps
                        .testCaseRepository()
                        .findByProblemIdOrderBySortOrder(submission.problemId())
                        .stream()
                        .collect(Collectors.toMap(TestCase::id, Function.identity()));
        List<SubmissionTestCaseView> views =
                rawResults.stream()
                        .filter(r -> caseById.containsKey(r.testCaseId()))
                        .map(r -> toTestCaseView(r, caseById.get(r.testCaseId()), actor))
                        .toList();
        return new SubmissionResultView(submission, views);
    }

    private void validateLanguage(ProgrammingLanguage language) {
        if (language != ProgrammingLanguage.JAVA) {
            throw new DomainValidationException(
                    "UNSUPPORTED_LANGUAGE", "Only JAVA submissions are supported");
        }
    }

    private Problem requireActiveProblem(long problemId) {
        return deps.problemRepository()
                .findById(problemId)
                .filter(Problem::active)
                .orElseThrow(
                        () -> new ResourceNotFoundException("Problem not found: " + problemId));
    }

    private Submission newQueuedSubmission(
            AuthenticatedActor actor, Problem problem, String fileName, String sourceCode) {
        String hash = deps.validationPolicy().computeSha256(sourceCode);
        Instant now = deps.clockPort().now();
        return new Submission(
                0L,
                actor.userId(),
                problem.id(),
                ProgrammingLanguage.JAVA,
                fileName,
                sourceCode,
                hash,
                SubmissionStatus.QUEUED,
                0,
                0,
                0,
                0,
                Optional.empty(),
                Optional.empty(),
                now,
                Optional.empty());
    }

    private void dispatchOrFail(Submission saved) {
        try {
            deps.dispatcher().dispatch(saved.id());
        } catch (RateLimitExceededException ex) {
            deps.submissionRepository()
                    .save(saved.failInternal("Submission queue is full", deps.clockPort().now()));
            throw ex;
        }
    }

    private void recordSubmissionAudit(
            AuthenticatedActor actor, Submission saved, RequestContext context) {
        String metadata =
                "{\"problemId\":"
                        + saved.problemId()
                        + ",\"sha256\":\""
                        + saved.codeSha256()
                        + "\"}";
        Target target = new Target("SUBMISSION", Long.toString(saved.id()), metadata);
        AuditRecordContext auditContext =
                new AuditRecordContext(AuditAction.SUBMISSION_CREATED, context, saved.createdAt());
        deps.auditLogPort().record(AuditEvent.forActor(actor, target, auditContext));
    }

    private Submission requireOwnedOrAdmin(long submissionId, AuthenticatedActor actor) {
        Submission submission =
                deps.submissionRepository()
                        .findById(submissionId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Submission not found: " + submissionId));
        if (!actor.isAdmin() && submission.userId() != actor.userId()) {
            throw new AccessDeniedDomainException(
                    "You do not have permission to view this submission");
        }
        return submission;
    }

    private SubmissionSummaryView toSummaryView(Submission submission) {
        String title =
                deps.problemRepository()
                        .findById(submission.problemId())
                        .map(Problem::title)
                        .orElse("Unknown Problem");
        return new SubmissionSummaryView(submission, title);
    }

    private SubmissionTestCaseView toTestCaseView(
            SubmissionTestResult result, TestCase testCase, AuthenticatedActor actor) {
        boolean expose = actor.canAuthorProblems() || testCase.isPubliclyVisible();
        return new SubmissionTestCaseView(
                testCase.id(),
                testCase.visibility(),
                result.verdict(),
                result.executionTimeMs(),
                result.memoryUsedKb(),
                expose ? Optional.of(testCase.input()) : Optional.empty(),
                expose ? Optional.of(testCase.expectedOutput()) : Optional.empty(),
                expose ? result.actualOutputExcerpt() : Optional.empty());
    }
}
