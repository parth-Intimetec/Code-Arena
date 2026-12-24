package com.codearena.domain.problem;

import com.codearena.contracts.problem.TestCaseVisibility;
import com.codearena.domain.audit.AuditEvent;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.port.AuditLogPort;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.ProblemHintRepositoryPort;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.RandomNumberPort;
import com.codearena.domain.port.TestCaseRepositoryPort;
import com.codearena.domain.port.TopicRepositoryPort;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

final class ProblemTestFakes {

    private ProblemTestFakes() {}

    static final class FixedClock implements ClockPort {
        private final Instant instant;

        FixedClock(Instant instant) {
            this.instant = instant;
        }

        @Override
        public Instant now() {
            return instant;
        }
    }

    static final class FixedRandom implements RandomNumberPort {
        private int nextValue;

        FixedRandom(int nextValue) {
            this.nextValue = nextValue;
        }

        @Override
        public int nextInt(int bound) {
            return Math.floorMod(nextValue, bound);
        }

        void setNextValue(int nextValue) {
            this.nextValue = nextValue;
        }
    }

    static final class InMemoryTopicRepository implements TopicRepositoryPort {
        private final Map<Long, Topic> store = new HashMap<>();
        private final AtomicLong seq = new AtomicLong(1L);

        @Override
        public Topic save(Topic topic) {
            long id = topic.id() > 0 ? topic.id() : seq.getAndIncrement();
            Topic saved = new Topic(id, topic.code(), topic.name(), topic.description());
            store.put(id, saved);
            return saved;
        }

        @Override
        public Optional<Topic> findById(long id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public Optional<Topic> findByCodeIgnoreCase(String code) {
            return store.values().stream().filter(t -> t.code().equalsIgnoreCase(code)).findFirst();
        }

        @Override
        public List<Topic> findAllByCodeIn(Collection<String> codes) {
            List<String> normalized = codes.stream().map(c -> c.toLowerCase(Locale.ROOT)).toList();
            return store.values().stream()
                    .filter(t -> normalized.contains(t.code().toLowerCase(Locale.ROOT)))
                    .sorted(Comparator.comparing(Topic::code))
                    .toList();
        }

        @Override
        public List<Topic> findAllOrderByCode() {
            return store.values().stream().sorted(Comparator.comparing(Topic::code)).toList();
        }

        @Override
        public boolean existsByCodeIgnoreCase(String code) {
            return findByCodeIgnoreCase(code).isPresent();
        }

        @Override
        public long count() {
            return store.size();
        }
    }

    static final class InMemoryProblemRepository implements ProblemRepositoryPort {
        private final Map<Long, Problem> store = new HashMap<>();
        private final AtomicLong seq = new AtomicLong(1L);

        @Override
        public Problem save(Problem problem) {
            long id = problem.id() > 0 ? problem.id() : seq.getAndIncrement();
            Problem saved = copyWithId(problem, id);
            store.put(id, saved);
            return saved;
        }

        @Override
        public Optional<Problem> findById(long id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public Optional<Problem> findBySlugIgnoreCase(String slug) {
            return store.values().stream().filter(p -> p.slug().equalsIgnoreCase(slug)).findFirst();
        }

        @Override
        public boolean existsBySlugIgnoreCase(String slug) {
            return findBySlugIgnoreCase(slug).isPresent();
        }

        @Override
        public PageSlice<Problem> findAll(ProblemFilter filter, PageRequest pageRequest) {
            List<Problem> filtered = matching(filter);
            int from = Math.min(pageRequest.page() * pageRequest.size(), filtered.size());
            int to = Math.min(from + pageRequest.size(), filtered.size());
            int totalPages = (int) Math.ceil((double) filtered.size() / pageRequest.size());
            return new PageSlice<>(
                    filtered.subList(from, to),
                    pageRequest.page(),
                    pageRequest.size(),
                    filtered.size(),
                    totalPages);
        }

        @Override
        public List<Long> findMatchingIds(ProblemFilter filter) {
            return matching(filter).stream().map(Problem::id).toList();
        }

        @Override
        public long count() {
            return store.size();
        }

        private List<Problem> matching(ProblemFilter filter) {
            return store.values().stream()
                    .filter(p -> matches(p, filter))
                    .sorted(Comparator.comparingLong(Problem::id))
                    .toList();
        }

        private boolean matches(Problem problem, ProblemFilter filter) {
            boolean activeOk = filter.includeInactive() || problem.active();
            boolean diffOk = filter.difficulty().map(d -> problem.difficulty() == d).orElse(true);
            boolean topicOk = filter.topicCode().map(code -> hasTopic(problem, code)).orElse(true);
            boolean queryOk =
                    filter.searchQuery()
                            .filter(q -> !q.isBlank())
                            .map(q -> matchesQuery(problem, q))
                            .orElse(true);
            return activeOk && diffOk && topicOk && queryOk;
        }

        private boolean hasTopic(Problem problem, String code) {
            return problem.topics().stream().anyMatch(t -> t.code().equalsIgnoreCase(code));
        }

        private boolean matchesQuery(Problem problem, String query) {
            String lower = query.trim().toLowerCase(Locale.ROOT);
            return problem.title().toLowerCase(Locale.ROOT).contains(lower)
                    || problem.slug().toLowerCase(Locale.ROOT).contains(lower);
        }

        private Problem copyWithId(Problem p, long id) {
            return new Problem(
                    id,
                    p.slug(),
                    p.title(),
                    p.difficulty(),
                    p.difficultyRating(),
                    p.descriptionMd(),
                    p.constraints(),
                    p.starterCode(),
                    p.timeLimitMs(),
                    p.memoryLimitKb(),
                    p.comparisonPolicy(),
                    p.active(),
                    p.createdBy(),
                    p.topics(),
                    p.createdAt(),
                    p.updatedAt(),
                    p.driverCode());
        }
    }

    static final class InMemoryTestCaseRepository implements TestCaseRepositoryPort {
        private final Map<Long, TestCase> store = new HashMap<>();
        private final AtomicLong seq = new AtomicLong(1L);

        @Override
        public TestCase save(TestCase tc) {
            long id = tc.id() > 0 ? tc.id() : seq.getAndIncrement();
            TestCase saved =
                    new TestCase(
                            id,
                            tc.problemId(),
                            tc.visibility(),
                            tc.input(),
                            tc.expectedOutput(),
                            tc.sortOrder(),
                            tc.active());
            store.put(id, saved);
            return saved;
        }

        @Override
        public List<TestCase> findByProblemIdOrderBySortOrder(long problemId) {
            return store.values().stream()
                    .filter(tc -> tc.problemId() == problemId)
                    .sorted(Comparator.comparingInt(TestCase::sortOrder))
                    .toList();
        }

        @Override
        public List<TestCase> findActiveByProblemIdAndVisibility(
                long problemId, TestCaseVisibility visibility) {
            return store.values().stream()
                    .filter(tc ->
                            tc.problemId() == problemId
                                    && tc.active()
                                    && tc.visibility() == visibility)
                    .sorted(Comparator.comparingInt(TestCase::sortOrder))
                    .toList();
        }

        @Override
        public boolean existsByProblemIdAndSortOrder(long problemId, int sortOrder) {
            return store.values().stream()
                    .anyMatch(tc -> tc.problemId() == problemId && tc.sortOrder() == sortOrder);
        }
    }

    static final class InMemoryHintRepository implements ProblemHintRepositoryPort {
        private final Map<String, ProblemHint> store = new HashMap<>();
        private final AtomicLong seq = new AtomicLong(1L);

        @Override
        public ProblemHint upsert(ProblemHint hint) {
            String key = hint.problemId() + ":" + hint.hintLevel();
            ProblemHint existing = store.get(key);
            long id = existing != null ? existing.id() : seq.getAndIncrement();
            ProblemHint saved =
                    new ProblemHint(id, hint.problemId(), hint.hintLevel(), hint.contentMd());
            store.put(key, saved);
            return saved;
        }

        @Override
        public List<ProblemHint> findByProblemIdOrderByHintLevel(long problemId) {
            return store.values().stream()
                    .filter(h -> h.problemId() == problemId)
                    .sorted(Comparator.comparingInt(ProblemHint::hintLevel))
                    .toList();
        }
    }

    static final class InMemoryAuditLog implements AuditLogPort {
        private final List<AuditEvent> events = new ArrayList<>();
        private final AtomicLong seq = new AtomicLong(1L);

        @Override
        public void record(AuditEvent event) {
            events.add(
                    new AuditEvent(
                            seq.getAndIncrement(),
                            event.actorUserId(),
                            event.actorRole(),
                            event.action(),
                            event.resourceType(),
                            event.resourceId(),
                            event.metadataJson(),
                            event.ipAddress(),
                            event.createdAt()));
        }

        @Override
        public PageSlice<AuditEvent> findLatest(PageRequest pageRequest) {
            return new PageSlice<>(List.copyOf(events), 0, 20, events.size(), 1);
        }

        List<AuditEvent> all() {
            return List.copyOf(events);
        }
    }
}
