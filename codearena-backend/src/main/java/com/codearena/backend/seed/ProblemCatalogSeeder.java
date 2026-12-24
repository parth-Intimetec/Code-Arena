package com.codearena.backend.seed;

import com.codearena.backend.config.DomainWiringConfig.ProblemStores;
import com.codearena.backend.config.SeedProperties;
import com.codearena.domain.exception.ResourceNotFoundException;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.ProblemHint;
import com.codearena.domain.problem.ProblemValidationPolicy;
import com.codearena.domain.problem.TestCase;
import com.codearena.domain.problem.Topic;
import com.codearena.domain.problem.UpsertHintCommand;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Component
public class ProblemCatalogSeeder implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(ProblemCatalogSeeder.class);
    private static final String TOPICS_LOCATION = "classpath:seed/topics.json";
    private static final String PROBLEMS_PATTERN = "classpath*:seed/problems/*.json";
    private static final long EXPECTED_TOPIC_COUNT = 10L;
    private static final long EXPECTED_PROBLEM_COUNT = 30L;
    private static final TypeReference<List<TopicSeedRecord>> TOPIC_LIST_TYPE =
            new TypeReference<>() {};

    private final SeedProperties properties;
    private final ProblemStores stores;
    private final SeedRuntime runtime;

    public ProblemCatalogSeeder(
            SeedProperties properties,
            ProblemStores stores,
            ProblemValidationPolicy validationPolicy,
            SeedIo io) {
        this.properties = properties;
        this.stores = stores;
        this.runtime = new SeedRuntime(validationPolicy, io);
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.enabled()) {
            return;
        }
        seedCatalog();
    }

    @Transactional
    public void seedCatalog() {
        if (isCatalogAlreadySeeded()) {
            LOG.info("Catalog already seeded; skipping seed packs");
            return;
        }
        int topicsSeeded = seedTopics();
        int problemsSeeded = seedProblemPacks();
        LOG.info(
                "Catalog seed completed idempotently ({} topics, {} new problems)",
                topicsSeeded,
                problemsSeeded);
    }

    private boolean isCatalogAlreadySeeded() {
        return stores.topicRepository().count() >= EXPECTED_TOPIC_COUNT
                && stores.problemRepository().count() >= EXPECTED_PROBLEM_COUNT;
    }

    private int seedTopics() {
        List<TopicSeedRecord> topics = readJson(TOPICS_LOCATION, TOPIC_LIST_TYPE);
        for (TopicSeedRecord seed : topics) {
            upsertTopic(seed);
        }
        return topics.size();
    }

    private void upsertTopic(TopicSeedRecord seed) {
        String code = runtime.policy().normalizeTopicCode(seed.code());
        if (stores.topicRepository().findByCodeIgnoreCase(code).isPresent()) {
            return;
        }
        stores.topicRepository()
                .save(new Topic(0L, code, seed.name().trim(), seed.description().trim()));
    }

    private int seedProblemPacks() {
        Resource[] resources = resolveProblemResources();
        int created = 0;
        for (Resource resource : resources) {
            ProblemSeedPack pack = readResource(resource, ProblemSeedPack.class);
            created += seedPack(pack);
        }
        return created;
    }

    private int seedPack(ProblemSeedPack pack) {
        int created = 0;
        for (ProblemSeedRecord seed : pack.problems()) {
            if (seedSingleProblem(seed)) {
                created++;
            }
        }
        return created;
    }

    private boolean seedSingleProblem(ProblemSeedRecord seed) {
        String slug = runtime.policy().normalizeSlug(seed.slug());
        Optional<Problem> existing = stores.problemRepository().findBySlugIgnoreCase(slug);
        boolean created = existing.isEmpty();
        Problem problem =
                existing.map(p -> syncDriverIfMissing(p, seed))
                        .orElseGet(() -> createProblem(slug, seed));
        seedTestCases(problem.id(), seed.testCases());
        seedHints(problem.id(), seed.hints());
        return created;
    }

    private Problem syncDriverIfMissing(Problem existing, ProblemSeedRecord seed) {
        if (existing.driverCode().isPresent()
                || seed.driverCode() == null
                || seed.driverCode().isBlank()) {
            return existing;
        }
        return stores.problemRepository().save(withStarterAndDriver(existing, seed));
    }

    private Problem withStarterAndDriver(Problem existing, ProblemSeedRecord seed) {
        return new Problem(
                existing.id(),
                existing.slug(),
                existing.title(),
                existing.difficulty(),
                existing.difficultyRating(),
                existing.descriptionMd(),
                existing.constraints(),
                seed.starterCode(),
                existing.timeLimitMs(),
                existing.memoryLimitKb(),
                existing.comparisonPolicy(),
                existing.active(),
                existing.createdBy(),
                existing.topics(),
                existing.createdAt(),
                runtime.io().clockPort().now(),
                Optional.of(seed.driverCode()));
    }

    private Problem createProblem(String slug, ProblemSeedRecord seed) {
        ProblemValidationPolicy policy = runtime.policy();
        policy.validateLimits(seed.timeLimitMs(), seed.memoryLimitKb());
        policy.validateStarterCode(seed.starterCode());
        List<Topic> topics = resolveTopics(policy.normalizeTopicCodes(seed.topics()));
        return stores.problemRepository().save(toDomainProblem(slug, seed, topics));
    }

    private Problem toDomainProblem(String slug, ProblemSeedRecord seed, List<Topic> topics) {
        ProblemValidationPolicy policy = runtime.policy();
        int rating =
                policy.resolveDifficultyRating(
                        seed.difficulty(), Optional.ofNullable(seed.difficultyRating()));
        Instant now = runtime.io().clockPort().now();
        return new Problem(
                0L,
                slug,
                seed.title().trim(),
                seed.difficulty(),
                rating,
                seed.descriptionMd(),
                policy.validateConstraints(seed.constraints()),
                seed.starterCode(),
                seed.timeLimitMs(),
                seed.memoryLimitKb(),
                seed.comparisonPolicy(),
                true,
                Optional.empty(),
                topics,
                now,
                now,
                Optional.ofNullable(seed.driverCode()).filter(code -> !code.isBlank()));
    }

    private void seedTestCases(long problemId, List<TestCaseSeedRecord> testCases) {
        for (TestCaseSeedRecord tc : testCases) {
            runtime.policy().validateSortOrder(tc.sortOrder());
            if (!stores.testCaseRepository()
                    .existsByProblemIdAndSortOrder(problemId, tc.sortOrder())) {
                stores.testCaseRepository()
                        .save(
                                new TestCase(
                                        0L,
                                        problemId,
                                        tc.visibility(),
                                        tc.input(),
                                        tc.expectedOutput(),
                                        tc.sortOrder(),
                                        true));
            }
        }
    }

    private void seedHints(long problemId, List<HintSeedRecord> hints) {
        List<UpsertHintCommand> commands =
                hints.stream()
                        .map(h -> new UpsertHintCommand(h.hintLevel(), h.contentMd()))
                        .toList();
        runtime.policy().validateHintBatch(commands);
        for (UpsertHintCommand cmd : commands) {
            stores.hintRepository()
                    .upsert(
                            new ProblemHint(
                                    0L, problemId, cmd.hintLevel(), cmd.contentMd().trim()));
        }
    }

    private List<Topic> resolveTopics(List<String> topicCodes) {
        List<Topic> topics = stores.topicRepository().findAllByCodeIn(topicCodes);
        if (topics.size() != topicCodes.size()) {
            throw new ResourceNotFoundException("Seed problem references unknown topic codes");
        }
        return topics;
    }

    private Resource[] resolveProblemResources() {
        try {
            Resource[] resources = runtime.io().resolver().getResources(PROBLEMS_PATTERN);
            Arrays.sort(
                    resources,
                    Comparator.comparing(r -> r.getFilename() == null ? "" : r.getFilename()));
            return resources;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to locate seed problem packs", ex);
        }
    }

    private <T> T readJson(String location, TypeReference<T> typeRef) {
        Resource resource = runtime.io().resolver().getResource(location);
        try (InputStream stream = resource.getInputStream()) {
            return runtime.io().jsonMapper().readValue(stream, typeRef);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to parse seed file: " + location, ex);
        }
    }

    private <T> T readResource(Resource resource, Class<T> type) {
        try (InputStream stream = resource.getInputStream()) {
            return runtime.io().jsonMapper().readValue(stream, type);
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "Failed to parse seed pack: " + resource.getFilename(), ex);
        }
    }

    private record SeedRuntime(ProblemValidationPolicy policy, SeedIo io) {}

    @Component
    public static class SeedIo {
        private final JsonMapper jsonMapper;
        private final ResourcePatternResolver resolver;
        private final ClockPort clockPort;

        public SeedIo(
                JsonMapper jsonMapper, ResourcePatternResolver resolver, ClockPort clockPort) {
            this.jsonMapper = jsonMapper;
            this.resolver = resolver;
            this.clockPort = clockPort;
        }

        JsonMapper jsonMapper() {
            return jsonMapper;
        }

        ResourcePatternResolver resolver() {
            return resolver;
        }

        ClockPort clockPort() {
            return clockPort;
        }
    }
}
