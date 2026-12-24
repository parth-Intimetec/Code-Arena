package com.codearena.domain.problem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.contracts.audit.AuditAction;
import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.problem.ComparisonPolicy;
import com.codearena.contracts.problem.Difficulty;
import com.codearena.contracts.problem.TestCaseVisibility;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.DuplicateResourceException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.problem.ProblemTestFakes.FixedClock;
import com.codearena.domain.problem.ProblemTestFakes.InMemoryAuditLog;
import com.codearena.domain.problem.ProblemTestFakes.InMemoryHintRepository;
import com.codearena.domain.problem.ProblemTestFakes.InMemoryProblemRepository;
import com.codearena.domain.problem.ProblemTestFakes.InMemoryTestCaseRepository;
import com.codearena.domain.problem.ProblemTestFakes.InMemoryTopicRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProblemAuthoringServiceTest {

    private static final RequestContext CTX = new RequestContext("127.0.0.1");
    private static final AuthenticatedActor LEARNER =
            new AuthenticatedActor(10L, "learner", UserRole.LEARNER);
    private static final AuthenticatedActor AUTHOR =
            new AuthenticatedActor(20L, "author", UserRole.PROBLEM_AUTHOR);
    private static final String STARTER =
            "public class Solution { public static void main(String[] args) {} }";

    private InMemoryAuditLog auditLog;
    private ProblemAuthoringService authoringService;

    @BeforeEach
    void setUp() {
        auditLog = new InMemoryAuditLog();
        ProblemAuthoringDependencies deps =
                new ProblemAuthoringDependencies(
                        new InMemoryTopicRepository(),
                        new InMemoryProblemRepository(),
                        new InMemoryTestCaseRepository(),
                        new InMemoryHintRepository(),
                        auditLog,
                        new FixedClock(Instant.parse("2026-12-19T12:00:00Z")),
                        new ProblemValidationPolicy());
        authoringService = new ProblemAuthoringService(deps);
    }

    @Test
    void deniesLearnerFromAllAuthoringMutations() {
        // Given
        CreateTopicCommand topicCmd = new CreateTopicCommand("arrays", "Arrays", "desc");

        // When / Then
        assertThatThrownBy(() -> authoringService.createTopic(topicCmd, LEARNER, CTX))
                .isInstanceOf(AccessDeniedDomainException.class);
        assertThatThrownBy(() -> authoringService.listAllTestCases(1L, LEARNER))
                .isInstanceOf(AccessDeniedDomainException.class);
        assertThatThrownBy(() -> authoringService.listHints(1L, LEARNER))
                .isInstanceOf(AccessDeniedDomainException.class);
    }

    @Test
    void createsUpdatesDeactivatesAndReactivatesProblemWithAuditEvents() {
        // Given
        authoringService.createTopic(
                new CreateTopicCommand("SLIDING_WINDOW", "Sliding Window", "Windows"), AUTHOR, CTX);
        CreateProblemCommand createCmd = sampleCreateCommand("burst-check");

        // When
        Problem created = authoringService.createProblem(createCmd, AUTHOR, CTX);
        Problem updated =
                authoringService.updateProblem(
                        created.id(), sampleUpdateCommand("Updated Title"), AUTHOR, CTX);
        Problem deactivated = authoringService.deactivateProblem(created.id(), AUTHOR, CTX);
        Problem reactivated = authoringService.activateProblem(created.id(), AUTHOR, CTX);

        // Then
        assertThat(created.difficultyRating()).isEqualTo(1400);
        assertThat(updated.title()).isEqualTo("Updated Title");
        assertThat(deactivated.active()).isFalse();
        assertThat(reactivated.active()).isTrue();
        assertThat(auditLog.all())
                .extracting(e -> e.action())
                .containsExactly(
                        AuditAction.TOPIC_CREATED,
                        AuditAction.PROBLEM_CREATED,
                        AuditAction.PROBLEM_UPDATED,
                        AuditAction.PROBLEM_DEACTIVATED,
                        AuditAction.PROBLEM_ACTIVATED);
    }

    @Test
    void rejectsDuplicateTopicSlugAndTestCaseSortOrder() {
        // Given
        CreateTopicCommand topicCmd = new CreateTopicCommand("arrays", "Arrays", "desc");
        authoringService.createTopic(topicCmd, AUTHOR, CTX);
        CreateTopicCommand slidingCmd =
                new CreateTopicCommand("sliding_window", "Sliding Window", "desc");
        authoringService.createTopic(slidingCmd, AUTHOR, CTX);
        Problem problem =
                authoringService.createProblem(sampleCreateCommand("unique-slug"), AUTHOR, CTX);
        CreateTestCaseCommand tc =
                new CreateTestCaseCommand(problem.id(), TestCaseVisibility.HIDDEN, "in", "out", 1);
        authoringService.addTestCase(tc, AUTHOR, CTX);

        // When / Then
        assertThatThrownBy(() -> authoringService.createTopic(topicCmd, AUTHOR, CTX))
                .isInstanceOf(DuplicateResourceException.class);
        assertThatThrownBy(() ->
                        authoringService.createProblem(
                                sampleCreateCommand("unique-slug"), AUTHOR, CTX))
                .isInstanceOf(DuplicateResourceException.class);
        assertThatThrownBy(() -> authoringService.addTestCase(tc, AUTHOR, CTX))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void upsertsAndListsFourLevelHints() {
        // Given
        authoringService.createTopic(
                new CreateTopicCommand("sliding_window", "Sliding Window", "desc"), AUTHOR, CTX);
        Problem problem =
                authoringService.createProblem(sampleCreateCommand("hint-target"), AUTHOR, CTX);
        List<UpsertHintCommand> batch =
                List.of(
                        new UpsertHintCommand(1, "Level 1"),
                        new UpsertHintCommand(2, "Level 2"),
                        new UpsertHintCommand(3, "Level 3"),
                        new UpsertHintCommand(4, "Level 4"));

        // When
        List<ProblemHint> saved = authoringService.upsertHints(problem.id(), batch, AUTHOR, CTX);
        List<ProblemHint> listed = authoringService.listHints(problem.id(), AUTHOR);

        // Then
        assertThat(saved).hasSize(4);
        assertThat(listed).extracting(ProblemHint::hintLevel).containsExactly(1, 2, 3, 4);
    }

    private CreateProblemCommand sampleCreateCommand(String slug) {
        return new CreateProblemCommand(
                slug,
                "Burst Check",
                Difficulty.MEDIUM,
                Optional.empty(),
                "Problem description",
                List.of("1 <= n <= 100"),
                STARTER,
                2000,
                262_144,
                ComparisonPolicy.TRIMMED_LINES,
                List.of("SLIDING_WINDOW"),
                Optional.empty());
    }

    private UpdateProblemCommand sampleUpdateCommand(String title) {
        return new UpdateProblemCommand(
                title,
                Difficulty.HARD,
                Optional.of(1900),
                "Updated description",
                List.of("1 <= n <= 200"),
                STARTER,
                3000,
                262_144,
                ComparisonPolicy.EXACT,
                List.of("sliding_window"),
                Optional.of("public class Main { public static void main(String[] a) {} }"));
    }
}
