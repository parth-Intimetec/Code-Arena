package com.codearena.domain.problem;

import com.codearena.contracts.audit.AuditAction;
import com.codearena.domain.audit.AuditEvent;
import com.codearena.domain.audit.AuditEvent.AuditRecordContext;
import com.codearena.domain.audit.AuditEvent.Target;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.DuplicateResourceException;
import com.codearena.domain.exception.ResourceNotFoundException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.problem.Problem.UpdatedProblemFields;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public class ProblemAuthoringService {

    private final ProblemAuthoringDependencies deps;

    public ProblemAuthoringService(ProblemAuthoringDependencies deps) {
        this.deps = deps;
    }

    public Topic createTopic(
            CreateTopicCommand command, AuthenticatedActor actor, RequestContext context) {
        requireAuthor(actor);
        String code = deps.validationPolicy().normalizeTopicCode(command.code());
        String name =
                deps.validationPolicy()
                        .requireNonBlank(
                                command.name(), "INVALID_TOPIC_NAME", "Topic name is required");
        String description =
                deps.validationPolicy()
                        .requireNonBlank(
                                command.description(),
                                "INVALID_TOPIC_DESC",
                                "Topic description is required");
        if (deps.topicRepository().existsByCodeIgnoreCase(code)) {
            throw new DuplicateResourceException("Topic code already exists: " + code);
        }
        Topic saved = deps.topicRepository().save(new Topic(0L, code, name, description));
        Target target =
                new Target("TOPIC", Long.toString(saved.id()), "{\"code\":\"" + code + "\"}");
        recordAudit(
                actor,
                target,
                new AuditRecordContext(AuditAction.TOPIC_CREATED, context, deps.clockPort().now()));
        return saved;
    }

    public Problem createProblem(
            CreateProblemCommand command, AuthenticatedActor actor, RequestContext context) {
        requireAuthor(actor);
        String slug = deps.validationPolicy().normalizeSlug(command.slug());
        if (deps.problemRepository().existsBySlugIgnoreCase(slug)) {
            throw new DuplicateResourceException("Problem slug already exists: " + slug);
        }
        UpdatedProblemFields fields = buildValidatedFields(toProblemFieldsInput(command));
        Instant now = deps.clockPort().now();
        Problem saved = deps.problemRepository().save(buildNewProblem(slug, fields, actor, now));
        Target target =
                new Target("PROBLEM", Long.toString(saved.id()), "{\"slug\":\"" + slug + "\"}");
        recordAudit(
                actor, target, new AuditRecordContext(AuditAction.PROBLEM_CREATED, context, now));
        return saved;
    }

    public Problem updateProblem(
            long problemId,
            UpdateProblemCommand command,
            AuthenticatedActor actor,
            RequestContext context) {
        requireAuthor(actor);
        Problem existing = requireProblem(problemId);
        UpdatedProblemFields fields = buildValidatedFields(toProblemFieldsInput(command));
        Instant now = deps.clockPort().now();
        Problem saved = deps.problemRepository().save(existing.applyUpdate(fields, now));
        Target target =
                new Target(
                        "PROBLEM",
                        Long.toString(saved.id()),
                        "{\"slug\":\"" + saved.slug() + "\"}");
        recordAudit(
                actor, target, new AuditRecordContext(AuditAction.PROBLEM_UPDATED, context, now));
        return saved;
    }

    public Problem deactivateProblem(
            long problemId, AuthenticatedActor actor, RequestContext context) {
        requireAuthor(actor);
        Problem existing = requireProblem(problemId);
        Instant now = deps.clockPort().now();
        Problem saved = existing.deactivate(now);
        return persistStatusChange(saved, AuditAction.PROBLEM_DEACTIVATED, actor, context);
    }

    public Problem activateProblem(
            long problemId, AuthenticatedActor actor, RequestContext context) {
        requireAuthor(actor);
        Problem existing = requireProblem(problemId);
        Instant now = deps.clockPort().now();
        Problem saved = existing.activate(now);
        return persistStatusChange(saved, AuditAction.PROBLEM_ACTIVATED, actor, context);
    }

    public List<ProblemHint> listHints(long problemId, AuthenticatedActor actor) {
        requireAuthor(actor);
        requireProblem(problemId);
        return deps.hintRepository().findByProblemIdOrderByHintLevel(problemId);
    }

    public List<TestCase> listAllTestCases(long problemId, AuthenticatedActor actor) {
        requireAuthor(actor);
        requireProblem(problemId);
        return deps.testCaseRepository().findByProblemIdOrderBySortOrder(problemId);
    }

    public TestCase addTestCase(
            CreateTestCaseCommand command, AuthenticatedActor actor, RequestContext context) {
        requireAuthor(actor);
        requireProblem(command.problemId());
        deps.validationPolicy().validateSortOrder(command.sortOrder());
        if (deps.testCaseRepository()
                .existsByProblemIdAndSortOrder(command.problemId(), command.sortOrder())) {
            throw new DuplicateResourceException(
                    "Test case sort order already exists: " + command.sortOrder());
        }
        TestCase saved = deps.testCaseRepository().save(newTestCase(command));
        String meta = "{\"visibility\":\"" + saved.visibility().name() + "\"}";
        Target target = new Target("PROBLEM", Long.toString(command.problemId()), meta);
        AuditRecordContext auditContext =
                new AuditRecordContext(
                        AuditAction.TEST_CASE_CREATED, context, deps.clockPort().now());
        recordAudit(actor, target, auditContext);
        return saved;
    }

    private TestCase newTestCase(CreateTestCaseCommand command) {
        return new TestCase(
                0L,
                command.problemId(),
                command.visibility(),
                command.input(),
                command.expectedOutput(),
                command.sortOrder(),
                true);
    }

    public List<ProblemHint> upsertHints(
            long problemId,
            List<UpsertHintCommand> commands,
            AuthenticatedActor actor,
            RequestContext context) {
        requireAuthor(actor);
        requireProblem(problemId);
        deps.validationPolicy().validateHintBatch(commands);
        for (UpsertHintCommand cmd : commands) {
            deps.hintRepository()
                    .upsert(
                            new ProblemHint(
                                    0L, problemId, cmd.hintLevel(), cmd.contentMd().trim()));
        }
        Target target =
                new Target(
                        "PROBLEM", Long.toString(problemId), "{\"count\":" + commands.size() + "}");
        recordAudit(
                actor,
                target,
                new AuditRecordContext(AuditAction.HINTS_UPDATED, context, deps.clockPort().now()));
        return deps.hintRepository().findByProblemIdOrderByHintLevel(problemId);
    }

    private Problem persistStatusChange(
            Problem updated, AuditAction action, AuthenticatedActor actor, RequestContext context) {
        Problem saved = deps.problemRepository().save(updated);
        Target target =
                new Target(
                        "PROBLEM",
                        Long.toString(saved.id()),
                        "{\"active\":" + saved.active() + "}");
        recordAudit(actor, target, new AuditRecordContext(action, context, saved.updatedAt()));
        return saved;
    }

    private ProblemFieldsInput toProblemFieldsInput(CreateProblemCommand command) {
        return new ProblemFieldsInput(
                command.title(),
                command.difficulty(),
                command.difficultyRating(),
                command.descriptionMd(),
                command.constraints(),
                command.starterCode(),
                command.timeLimitMs(),
                command.memoryLimitKb(),
                command.comparisonPolicy(),
                command.topicCodes(),
                command.driverCode());
    }

    private ProblemFieldsInput toProblemFieldsInput(UpdateProblemCommand command) {
        return new ProblemFieldsInput(
                command.title(),
                command.difficulty(),
                command.difficultyRating(),
                command.descriptionMd(),
                command.constraints(),
                command.starterCode(),
                command.timeLimitMs(),
                command.memoryLimitKb(),
                command.comparisonPolicy(),
                command.topicCodes(),
                command.driverCode());
    }

    private UpdatedProblemFields buildValidatedFields(ProblemFieldsInput input) {
        ProblemValidationPolicy policy = deps.validationPolicy();
        policy.validateLimits(input.timeLimitMs(), input.memoryLimitKb());
        policy.validateStarterCode(input.starterCode());
        List<Topic> topics = resolveTopics(policy.normalizeTopicCodes(input.topicCodes()));
        return new UpdatedProblemFields(
                policy.requireNonBlank(input.title(), "INVALID_TITLE", "Title is required"),
                input.difficulty(),
                policy.resolveDifficultyRating(input.difficulty(), input.difficultyRating()),
                policy.requireNonBlank(
                        input.descriptionMd(), "INVALID_DESC", "Description is required"),
                policy.validateConstraints(input.constraints()),
                input.starterCode(),
                input.timeLimitMs(),
                input.memoryLimitKb(),
                input.comparisonPolicy(),
                topics,
                input.driverCode().map(String::trim).filter(s -> !s.isEmpty()));
    }

    private record ProblemFieldsInput(
            String title,
            com.codearena.contracts.problem.Difficulty difficulty,
            Optional<Integer> difficultyRating,
            String descriptionMd,
            List<String> constraints,
            String starterCode,
            int timeLimitMs,
            int memoryLimitKb,
            com.codearena.contracts.problem.ComparisonPolicy comparisonPolicy,
            List<String> topicCodes,
            Optional<String> driverCode) {}

    private Problem buildNewProblem(
            String slug, UpdatedProblemFields fields, AuthenticatedActor actor, Instant now) {
        return new Problem(
                0L,
                slug,
                fields.title(),
                fields.difficulty(),
                fields.difficultyRating(),
                fields.descriptionMd(),
                fields.constraints(),
                fields.starterCode(),
                fields.timeLimitMs(),
                fields.memoryLimitKb(),
                fields.comparisonPolicy(),
                true,
                Optional.of(actor.userId()),
                fields.topics(),
                now,
                now,
                fields.driverCode());
    }

    private List<Topic> resolveTopics(List<String> topicCodes) {
        List<Topic> topics = deps.topicRepository().findAllByCodeIn(topicCodes);
        if (topics.size() != topicCodes.size()) {
            throw new ResourceNotFoundException("One or more topic codes were not found");
        }
        return topics;
    }

    private Problem requireProblem(long problemId) {
        return deps.problemRepository()
                .findById(problemId)
                .orElseThrow(
                        () -> new ResourceNotFoundException("Problem not found: " + problemId));
    }

    private void requireAuthor(AuthenticatedActor actor) {
        if (!actor.canAuthorProblems()) {
            throw new AccessDeniedDomainException("Problem author or administrator role required");
        }
    }

    private void recordAudit(
            AuthenticatedActor actor, Target target, AuditRecordContext auditContext) {
        deps.auditLogPort().record(AuditEvent.forActor(actor, target, auditContext));
    }
}
