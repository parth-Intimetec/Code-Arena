package com.codearena.domain.learning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.learning.AiProviderType;
import com.codearena.contracts.learning.CoachMode;
import com.codearena.contracts.learning.GuidanceSource;
import com.codearena.contracts.problem.ComparisonPolicy;
import com.codearena.contracts.problem.Difficulty;
import com.codearena.contracts.submission.ProgrammingLanguage;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.AiProviderUnavailableException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.port.AiCoachPort;
import com.codearena.domain.port.AiRuntimeControlPort;
import com.codearena.domain.port.ProblemHintRepositoryPort;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.SubmissionQualityRepositoryPort;
import com.codearena.domain.port.SubmissionRepositoryPort;
import com.codearena.domain.port.UserProgressRepositoryPort;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.ProblemFilter;
import com.codearena.domain.problem.ProblemHint;
import com.codearena.domain.problem.Topic;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.submission.Submission;
import com.codearena.domain.submission.SubmissionTestResult;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ProblemCoachServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");
    private static final AuthenticatedActor OWNER =
            new AuthenticatedActor(1L, "alice", UserRole.LEARNER);
    private static final AuthenticatedActor OTHER =
            new AuthenticatedActor(2L, "bob", UserRole.LEARNER);

    @Test
    void fallsBackToDbHintsTracksHintLevelAndSanitizesAiLeaks() {
        // Given
        Map<String, UserProblemProgress> progressStore = new HashMap<>();
        ProblemCoachService fallbackService = buildService(progressStore, false, false);
        CoachCommand l2 = new CoachCommand(CoachMode.HINT, Optional.empty(), Optional.of(2));

        // When
        CoachGuidance fallback = fallbackService.coachProblem(10L, l2, OWNER);

        // Then
        assertThat(fallback.source()).isEqualTo(GuidanceSource.FALLBACK_DETERMINISTIC);
        assertThat(fallback.guidanceMessage()).contains("Curated hint L2");
        assertThat(progressStore.get("1:10").highestHintLevelUsed()).isEqualTo(2);

        ProblemCoachService leakyAiService = buildService(progressStore, true, true);
        CoachGuidance sanitized =
                leakyAiService.coachProblem(
                        10L,
                        new CoachCommand(CoachMode.GUIDED, Optional.empty(), Optional.of(1)),
                        OWNER);
        assertThat(sanitized.source()).isEqualTo(GuidanceSource.AI);
        assertThat(sanitized.guidanceMessage()).doesNotContain("public class Solution");
    }

    @Test
    void enforcesBolaOnSubmissionReviewAndFallsBackWhenAiUnavailable() {
        // Given
        ProblemCoachService service = buildService(new HashMap<>(), false, false);

        // When
        SubmissionAiReview review = service.reviewSubmission(50L, OWNER);

        // Then
        assertThat(review.source()).isEqualTo(GuidanceSource.FALLBACK_DETERMINISTIC);
        assertThat(review.summary()).contains("ACCEPTED");
        assertThatThrownBy(() -> service.reviewSubmission(50L, OTHER))
                .isInstanceOf(AccessDeniedDomainException.class);
    }

    private ProblemCoachService buildService(
            Map<String, UserProblemProgress> progressStore, boolean aiEnabled, boolean leakCode) {
        Problem problem = sampleProblem();
        Submission sub = sampleSubmission();
        CoachServiceDependencies deps =
                new CoachServiceDependencies(
                        problemRepo(problem),
                        hintRepo(),
                        submissionRepo(sub),
                        qualityRepo(),
                        progressRepo(progressStore),
                        aiPort(leakCode),
                        runtimeControl(aiEnabled),
                        new CodeLeakGuardPolicy(),
                        () -> NOW);
        return new ProblemCoachService(deps);
    }

    private Problem sampleProblem() {
        Topic t = new Topic(1L, "arrays", "Arrays", "Indexed sequences");
        return new Problem(
                10L,
                "crate-pair",
                "Crate Pair",
                Difficulty.EASY,
                1000,
                "desc",
                List.of("1 <= n <= 10"),
                "public class Solution {}",
                2000,
                262_144,
                ComparisonPolicy.TRIMMED_LINES,
                true,
                Optional.empty(),
                List.of(t),
                NOW,
                NOW,
                Optional.empty());
    }

    private Submission sampleSubmission() {
        return new Submission(
                50L,
                OWNER.userId(),
                10L,
                ProgrammingLanguage.JAVA,
                "Solution.java",
                "public class Solution {}",
                "sha",
                SubmissionStatus.ACCEPTED,
                5,
                5,
                12,
                0,
                Optional.empty(),
                Optional.of(95),
                NOW,
                Optional.of(NOW));
    }

    private ProblemRepositoryPort problemRepo(Problem problem) {
        return new SingleProblemRepo(problem);
    }

    private record SingleProblemRepo(Problem problem) implements ProblemRepositoryPort {
        @Override
        public Problem save(Problem p) {
            return p;
        }

        @Override
        public Optional<Problem> findById(long id) {
            return id == problem.id() ? Optional.of(problem) : Optional.empty();
        }

        @Override
        public Optional<Problem> findBySlugIgnoreCase(String s) {
            return Optional.empty();
        }

        @Override
        public boolean existsBySlugIgnoreCase(String s) {
            return false;
        }

        @Override
        public PageSlice<Problem> findAll(ProblemFilter f, PageRequest p) {
            return new PageSlice<>(List.of(), 0, 20, 0, 0);
        }

        @Override
        public List<Long> findMatchingIds(ProblemFilter f) {
            return List.of();
        }

        @Override
        public long count() {
            return 1L;
        }
    }

    private ProblemHintRepositoryPort hintRepo() {
        return new ProblemHintRepositoryPort() {
            @Override
            public ProblemHint upsert(ProblemHint h) {
                return h;
            }

            @Override
            public List<ProblemHint> findByProblemIdOrderByHintLevel(long id) {
                return List.of(new ProblemHint(1L, id, 2, "Curated hint L2"));
            }
        };
    }

    private SubmissionRepositoryPort submissionRepo(Submission sub) {
        return new SubmissionRepositoryPort() {
            @Override
            public Submission save(Submission s) {
                return s;
            }

            @Override
            public Optional<Submission> findById(long id) {
                return id == sub.id() ? Optional.of(sub) : Optional.empty();
            }

            @Override
            public PageSlice<Submission> findByUserId(long u, PageRequest p) {
                return new PageSlice<>(List.of(), 0, 20, 0, 0);
            }

            @Override
            public void saveTestResults(long id, List<SubmissionTestResult> r) {}

            @Override
            public List<SubmissionTestResult> findTestResultsBySubmissionId(long id) {
                return List.of();
            }
        };
    }

    private SubmissionQualityRepositoryPort qualityRepo() {
        return new SubmissionQualityRepositoryPort() {
            @Override
            public void replaceFindings(long id, List<QualityFinding> f) {}

            @Override
            public List<QualityFinding> findBySubmissionId(long id) {
                return List.of();
            }
        };
    }

    private UserProgressRepositoryPort progressRepo(Map<String, UserProblemProgress> store) {
        return new UserProgressRepositoryPort() {
            @Override
            public Optional<UserProblemProgress> findByUserIdAndProblemId(long u, long p) {
                return Optional.ofNullable(store.get(u + ":" + p));
            }

            @Override
            public UserProblemProgress save(UserProblemProgress progress) {
                store.put(progress.userId() + ":" + progress.problemId(), progress);
                return progress;
            }

            @Override
            public List<UserProblemProgress> findByUserId(long u) {
                return List.copyOf(store.values());
            }

            @Override
            public int countSolvedByUserId(long u) {
                return 0;
            }
        };
    }

    private AiCoachPort aiPort(boolean leakCode) {
        return new AiCoachPort() {
            @Override
            public AiGuidanceResult generateGuidance(CoachPromptContext ctx) {
                String msg =
                        leakCode
                                ? "Use ```java\npublic class Solution {}\n```"
                                : "Think about complements.";
                return new AiGuidanceResult(msg, List.of("Why?"), List.of("Hashing"));
            }

            @Override
            public AiCodeReviewResult generateCodeReview(CodeReviewPromptContext ctx) {
                throw new AiProviderUnavailableException("offline");
            }

            @Override
            public String generateRoadmapSummary(List<TopicRecommendation> recs) {
                throw new AiProviderUnavailableException("offline");
            }
        };
    }

    private AiRuntimeControlPort runtimeControl(boolean enabled) {
        return new AiRuntimeControlPort() {
            @Override
            public boolean isAiEnabled() {
                return enabled;
            }

            @Override
            public void setAiEnabled(boolean next) {}

            @Override
            public AiProviderType activeProvider() {
                return AiProviderType.GEMINI;
            }

            @Override
            public String circuitBreakerState() {
                return "CLOSED";
            }
        };
    }
}
