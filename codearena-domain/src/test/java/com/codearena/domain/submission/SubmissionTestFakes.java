package com.codearena.domain.submission;

import com.codearena.contracts.problem.TestCaseVisibility;
import com.codearena.domain.audit.AuditEvent;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.exception.RateLimitExceededException;
import com.codearena.domain.exception.UnsafeCodeSubmissionException;
import com.codearena.domain.port.AuditLogPort;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.CodeExecutionPort;
import com.codearena.domain.port.CodeQualityAnalyzerPort;
import com.codearena.domain.port.CodeSecurityScannerPort;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.QualityRuleRepositoryPort;
import com.codearena.domain.port.SubmissionDispatcherPort;
import com.codearena.domain.port.SubmissionQualityRepositoryPort;
import com.codearena.domain.port.SubmissionRateLimiterPort;
import com.codearena.domain.port.SubmissionRepositoryPort;
import com.codearena.domain.port.TestCaseRepositoryPort;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.ProblemFilter;
import com.codearena.domain.problem.TestCase;
import com.codearena.domain.quality.CodeQualityReport;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.quality.QualityRuleConfig;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

final class SubmissionTestFakes {

    private SubmissionTestFakes() {}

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

    static final class InMemorySubmissionRepository implements SubmissionRepositoryPort {
        private final Map<Long, Submission> store = new HashMap<>();
        private final Map<Long, List<SubmissionTestResult>> results = new HashMap<>();
        private final AtomicLong seq = new AtomicLong(1L);

        @Override
        public Submission save(Submission s) {
            long id = s.id() > 0 ? s.id() : seq.getAndIncrement();
            Submission saved =
                    new Submission(
                            id,
                            s.userId(),
                            s.problemId(),
                            s.language(),
                            s.fileName(),
                            s.sourceCode(),
                            s.codeSha256(),
                            s.status(),
                            s.passedTestCases(),
                            s.totalTestCases(),
                            s.executionTimeMs(),
                            s.memoryUsedKb(),
                            s.compilerOutput(),
                            s.qualityScore(),
                            s.createdAt(),
                            s.completedAt());
            store.put(id, saved);
            return saved;
        }

        @Override
        public Optional<Submission> findById(long id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public PageSlice<Submission> findByUserId(long userId, PageRequest pageRequest) {
            List<Submission> list =
                    store.values().stream()
                            .filter(s -> s.userId() == userId)
                            .sorted(Comparator.comparingLong(Submission::id).reversed())
                            .toList();
            return new PageSlice<>(
                    list, 0, pageRequest.size(), list.size(), list.isEmpty() ? 0 : 1);
        }

        @Override
        public void saveTestResults(long submissionId, List<SubmissionTestResult> list) {
            results.put(submissionId, List.copyOf(list));
        }

        @Override
        public List<SubmissionTestResult> findTestResultsBySubmissionId(long submissionId) {
            return results.getOrDefault(submissionId, List.of());
        }
    }

    static final class InMemoryProblemLookup implements ProblemRepositoryPort {
        private final Map<Long, Problem> store = new HashMap<>();

        void put(Problem problem) {
            store.put(problem.id(), problem);
        }

        @Override
        public Problem save(Problem problem) {
            store.put(problem.id(), problem);
            return problem;
        }

        @Override
        public Optional<Problem> findById(long id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public Optional<Problem> findBySlugIgnoreCase(String slug) {
            return Optional.empty();
        }

        @Override
        public boolean existsBySlugIgnoreCase(String slug) {
            return false;
        }

        @Override
        public PageSlice<Problem> findAll(ProblemFilter filter, PageRequest pageRequest) {
            return new PageSlice<>(List.of(), 0, 20, 0, 0);
        }

        @Override
        public List<Long> findMatchingIds(ProblemFilter filter) {
            return List.of();
        }

        @Override
        public long count() {
            return store.size();
        }
    }

    static final class InMemoryTestCaseLookup implements TestCaseRepositoryPort {
        private final List<TestCase> store = new ArrayList<>();

        void add(TestCase testCase) {
            store.add(testCase);
        }

        @Override
        public TestCase save(TestCase testCase) {
            store.add(testCase);
            return testCase;
        }

        @Override
        public List<TestCase> findByProblemIdOrderBySortOrder(long problemId) {
            return store.stream().filter(t -> t.problemId() == problemId).toList();
        }

        @Override
        public List<TestCase> findActiveByProblemIdAndVisibility(
                long problemId, TestCaseVisibility visibility) {
            return List.of();
        }

        @Override
        public boolean existsByProblemIdAndSortOrder(long problemId, int sortOrder) {
            return false;
        }
    }

    static final class ToggleRateLimiter implements SubmissionRateLimiterPort {
        private boolean blocked;

        void setBlocked(boolean blocked) {
            this.blocked = blocked;
        }

        @Override
        public void assertAllowed(long userId) {
            if (blocked) {
                throw new RateLimitExceededException("Rate limit exceeded");
            }
        }
    }

    static final class ToggleSecurityScanner implements CodeSecurityScannerPort {
        private boolean reject;

        void setReject(boolean reject) {
            this.reject = reject;
        }

        @Override
        public void scanOrThrow(String sourceCode) {
            if (reject) {
                throw new UnsafeCodeSubmissionException("Blocked unsafe API");
            }
        }
    }

    static final class RecordingDispatcher implements SubmissionDispatcherPort {
        private final List<Long> dispatchedIds = new ArrayList<>();
        private boolean rejectQueue;

        void setRejectQueue(boolean rejectQueue) {
            this.rejectQueue = rejectQueue;
        }

        @Override
        public void dispatch(long submissionId) {
            if (rejectQueue) {
                throw new RateLimitExceededException("Queue full");
            }
            dispatchedIds.add(submissionId);
        }

        List<Long> dispatchedIds() {
            return List.copyOf(dispatchedIds);
        }
    }

    static final class RecordingAuditLog implements AuditLogPort {
        private final List<AuditEvent> events = new ArrayList<>();

        @Override
        public void record(AuditEvent event) {
            events.add(event);
        }

        @Override
        public PageSlice<AuditEvent> findLatest(PageRequest pageRequest) {
            return new PageSlice<>(List.copyOf(events), 0, 20, events.size(), 1);
        }

        List<AuditEvent> all() {
            return List.copyOf(events);
        }
    }

    static final class StubExecutionPort implements CodeExecutionPort {
        private ExecutionOutcome nextOutcome;

        void setNextOutcome(ExecutionOutcome nextOutcome) {
            this.nextOutcome = nextOutcome;
        }

        @Override
        public ExecutionOutcome execute(ExecutionRequest request) {
            return nextOutcome;
        }
    }

    static final class NoOpQualityAnalyzer implements CodeQualityAnalyzerPort {
        @Override
        public CodeQualityReport analyze(String sourceCode, List<QualityRuleConfig> activeRules) {
            return CodeQualityReport.unanalyzed();
        }
    }

    static final class EmptyQualityRuleRepository implements QualityRuleRepositoryPort {
        @Override
        public List<QualityRuleConfig> findAllOrderByRuleCode() {
            return List.of();
        }

        @Override
        public List<QualityRuleConfig> findAllEnabledOrderByRuleCode() {
            return List.of();
        }

        @Override
        public Optional<QualityRuleConfig> findByRuleCodeIgnoreCase(String ruleCode) {
            return Optional.empty();
        }

        @Override
        public QualityRuleConfig save(QualityRuleConfig rule) {
            return rule;
        }
    }

    static final class InMemorySubmissionQualityRepository
            implements SubmissionQualityRepositoryPort {
        private final Map<Long, List<QualityFinding>> store = new HashMap<>();

        @Override
        public void replaceFindings(long submissionId, List<QualityFinding> findings) {
            store.put(submissionId, List.copyOf(findings));
        }

        @Override
        public List<QualityFinding> findBySubmissionId(long submissionId) {
            return store.getOrDefault(submissionId, List.of());
        }
    }
}
