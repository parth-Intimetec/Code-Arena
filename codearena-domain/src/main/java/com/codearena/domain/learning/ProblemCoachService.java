package com.codearena.domain.learning;

import com.codearena.contracts.learning.CoachMode;
import com.codearena.contracts.learning.GuidanceSource;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.AiProviderUnavailableException;
import com.codearena.domain.exception.ResourceNotFoundException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.ProblemHint;
import com.codearena.domain.problem.Topic;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.submission.Submission;
import java.time.Instant;
import java.util.List;

public class ProblemCoachService {

    private static final String ADVISORY_NOTE =
            "Guidance is advisory and designed to strengthen independent problem solving.";

    private final CoachServiceDependencies deps;

    public ProblemCoachService(CoachServiceDependencies deps) {
        this.deps = deps;
    }

    public CoachGuidance coachProblem(
            long problemId, CoachCommand command, AuthenticatedActor actor) {
        Problem problem = requireActiveProblem(problemId);
        int level = command.hintLevel().orElse(1);
        recordHintIfUnsolved(actor.userId(), problemId, level);
        String userMessage = command.userMessage().orElse("");
        CoachPromptContext prompt = buildPromptContext(problem, level, command.mode(), userMessage);
        return resolveGuidance(problem, level, command.mode(), prompt);
    }

    public CoachGuidance requestNextHint(
            long problemId, NextHintCommand command, AuthenticatedActor actor) {
        int nextLevel = Math.min(4, command.currentHintLevel() + 1);
        CoachCommand coachCmd =
                new CoachCommand(
                        CoachMode.HINT,
                        command.userAttemptSummary(),
                        java.util.Optional.of(nextLevel));
        return coachProblem(problemId, coachCmd, actor);
    }

    public SubmissionAiReview reviewSubmission(long submissionId, AuthenticatedActor actor) {
        Submission submission = requireOwnedOrAdmin(submissionId, actor);
        Problem problem = requireActiveProblem(submission.problemId());
        List<QualityFinding> findings = deps.qualityRepository().findBySubmissionId(submissionId);
        List<String> findingTexts =
                findings.stream()
                        .map(f ->
                                "Line "
                                        + f.lineNumber()
                                        + " ["
                                        + f.ruleCode()
                                        + "]: "
                                        + f.message())
                        .toList();
        return resolveReview(submission, problem, findingTexts);
    }

    private CoachGuidance resolveGuidance(
            Problem problem, int level, CoachMode mode, CoachPromptContext prompt) {
        if (deps.aiRuntimeControl().isAiEnabled()) {
            try {
                AiGuidanceResult result = deps.aiCoachPort().generateGuidance(prompt);
                String safeMessage = deps.codeLeakGuard().sanitize(result.guidanceMessage(), level);
                return new CoachGuidance(
                        problem.id(),
                        level,
                        mode,
                        GuidanceSource.AI,
                        safeMessage,
                        result.guidingQuestions(),
                        result.suggestedConcepts(),
                        ADVISORY_NOTE);
            } catch (AiProviderUnavailableException ignored) {
                // Fall back deterministically to curated DB hints.
            }
        }
        return fallbackGuidance(problem, level, mode);
    }

    private CoachGuidance fallbackGuidance(Problem problem, int level, CoachMode mode) {
        String hintText = lookupCuratedHint(problem.id(), level);
        List<String> concepts = problem.topics().stream().map(Topic::name).toList();
        List<String> questions =
                List.of(
                        "What invariant must hold after processing each input element?",
                        "Which boundary case from the constraints could break your current idea?");
        return new CoachGuidance(
                problem.id(),
                level,
                mode,
                GuidanceSource.FALLBACK_DETERMINISTIC,
                deps.codeLeakGuard().sanitize(hintText, level),
                questions,
                concepts,
                ADVISORY_NOTE);
    }

    private String lookupCuratedHint(long problemId, int level) {
        List<ProblemHint> hints = deps.hintRepository().findByProblemIdOrderByHintLevel(problemId);
        return hints.stream()
                .filter(h -> h.hintLevel() == level)
                .map(ProblemHint::contentMd)
                .findFirst()
                .orElse(
                        "Focus on the problem constraints and trace a small input by hand"
                                + " before coding.");
    }

    private SubmissionAiReview resolveReview(
            Submission submission, Problem problem, List<String> findingTexts) {
        if (deps.aiRuntimeControl().isAiEnabled()) {
            try {
                CodeReviewPromptContext ctx =
                        new CodeReviewPromptContext(
                                problem.title(),
                                submission.status(),
                                submission.passedTestCases(),
                                submission.totalTestCases(),
                                submission.sourceCode(),
                                findingTexts);
                AiCodeReviewResult review = deps.aiCoachPort().generateCodeReview(ctx);
                return new SubmissionAiReview(
                        submission.id(),
                        GuidanceSource.AI,
                        review.summary(),
                        review.complexityAssessment(),
                        review.improvementSuggestions(),
                        ADVISORY_NOTE);
            } catch (AiProviderUnavailableException ignored) {
                // Fall back deterministically to test verdict + AST findings.
            }
        }
        return fallbackReview(submission, findingTexts);
    }

    private SubmissionAiReview fallbackReview(Submission submission, List<String> findingTexts) {
        String summary =
                "Verdict: "
                        + submission.status()
                        + " ("
                        + submission.passedTestCases()
                        + "/"
                        + submission.totalTestCases()
                        + " tests passed).";
        String complexity =
                "Automated static complexity check cannot prove tight asymptotic bounds without"
                        + " profiling larger inputs.";
        List<String> suggestions =
                findingTexts.isEmpty()
                        ? List.of("No static quality issues reported; review edge cases.")
                        : findingTexts;
        return new SubmissionAiReview(
                submission.id(),
                GuidanceSource.FALLBACK_DETERMINISTIC,
                summary,
                complexity,
                suggestions,
                ADVISORY_NOTE);
    }

    private void recordHintIfUnsolved(long userId, long problemId, int level) {
        Instant now = deps.clockPort().now();
        UserProblemProgress current =
                deps.progressRepository()
                        .findByUserIdAndProblemId(userId, problemId)
                        .orElseGet(() -> UserProblemProgress.empty(userId, problemId, now));
        UserProblemProgress updated = current.recordHintLevel(level, now);
        if (updated != current) {
            deps.progressRepository().save(updated);
        }
    }

    private CoachPromptContext buildPromptContext(
            Problem problem, int level, CoachMode mode, String userMessage) {
        List<String> topicNames = problem.topics().stream().map(Topic::name).toList();
        return new CoachPromptContext(
                problem.title(), problem.descriptionMd(), topicNames, level, mode, userMessage);
    }

    private Problem requireActiveProblem(long problemId) {
        return deps.problemRepository()
                .findById(problemId)
                .filter(Problem::active)
                .orElseThrow(
                        () -> new ResourceNotFoundException("Problem not found: " + problemId));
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
                    "You do not have permission to review this submission");
        }
        return submission;
    }
}
