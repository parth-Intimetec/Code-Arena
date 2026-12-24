package com.codearena.domain.learning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.learning.AiProviderType;
import com.codearena.contracts.learning.GuidanceSource;
import com.codearena.contracts.problem.ComparisonPolicy;
import com.codearena.contracts.problem.Difficulty;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.AiProviderUnavailableException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.port.AiCoachPort;
import com.codearena.domain.port.AiRuntimeControlPort;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.TopicRepositoryPort;
import com.codearena.domain.port.UserProgressRepositoryPort;
import com.codearena.domain.port.UserTopicStatsRepositoryPort;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.ProblemFilter;
import com.codearena.domain.problem.Topic;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LearningRecommendationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-23T12:00:00Z");
    private static final AuthenticatedActor LEARNER =
            new AuthenticatedActor(10L, "alice", UserRole.LEARNER);
    private static final AuthenticatedActor OTHER_LEARNER =
            new AuthenticatedActor(11L, "bob", UserRole.LEARNER);
    private static final AuthenticatedActor ADMIN =
            new AuthenticatedActor(1L, "admin", UserRole.ADMIN);
    private static final Topic ARRAYS = new Topic(1L, "ARRAYS", "Arrays", "Index and scan arrays");

    @Test
    void enforcesOwnershipAndAllowsAdminAccess() {
        LearningRecommendationService service = buildService(List.of(), true, false);

        assertThatThrownBy(() -> service.getRecommendations(OTHER_LEARNER, 10L))
                .isInstanceOf(AccessDeniedDomainException.class);
        assertThat(service.getRecommendations(ADMIN, 10L).recommendations()).isEmpty();
    }

    @Test
    void returnsDeterministicMessageWhenNoWeakTopicsExist() {
        LearningRecommendationService service = buildService(List.of(), true, false);

        UserRecommendationsView view = service.getRecommendations(LEARNER, 10L);

        assertThat(view.recommendations()).isEmpty();
        assertThat(view.roadmapSource()).isEqualTo(GuidanceSource.FALLBACK_DETERMINISTIC);
        assertThat(view.studyRoadmapSummary()).contains("No repeated logic failure streaks");
    }

    @Test
    void usesAiRoadmapSummaryForWeakTopicsWhenAvailable() {
        UserTopicStats streak = new UserTopicStats(10L, 1L, 2, 0, 2, NOW);
        LearningRecommendationService service = buildService(List.of(streak), true, false);

        UserRecommendationsView view = service.getRecommendations(LEARNER, 10L);

        assertThat(view.roadmapSource()).isEqualTo(GuidanceSource.AI);
        assertThat(view.studyRoadmapSummary()).isEqualTo("Focus on Arrays first.");
        assertThat(view.recommendations()).hasSize(1);
        assertThat(view.recommendations().getFirst().recommendedProblems())
                .extracting(RecommendedProblem::problemId)
                .containsExactly(20L);
    }

    @Test
    void fallsBackDeterministicallyWhenAiProviderFails() {
        UserTopicStats streak = new UserTopicStats(10L, 1L, 2, 0, 3, NOW);
        LearningRecommendationService service = buildService(List.of(streak), true, true);

        UserRecommendationsView view = service.getRecommendations(LEARNER, 10L);

        assertThat(view.roadmapSource()).isEqualTo(GuidanceSource.FALLBACK_DETERMINISTIC);
        assertThat(view.studyRoadmapSummary()).contains("Prioritize revisiting: Arrays");
    }

    private LearningRecommendationService buildService(
            List<UserTopicStats> stats, boolean aiEnabled, boolean aiFails) {
        Problem solved = makeProblem(19L, "solved-one", Difficulty.EASY);
        Problem unsolved = makeProblem(20L, "unsolved-one", Difficulty.EASY);
        UserProblemProgress solvedProgress =
                new UserProblemProgress(
                        10L, 19L, 1, Optional.of(NOW), Optional.of(10), Optional.of(90), 0, NOW);
        RecommendationDependencies deps =
                new RecommendationDependencies(
                        topicStatsRepo(stats),
                        progressRepo(List.of(solvedProgress)),
                        topicRepo(),
                        problemRepo(List.of(solved, unsolved)),
                        new RecommendationPolicy(),
                        fakeCoach(aiFails),
                        fakeRuntime(aiEnabled));
        return new LearningRecommendationService(deps);
    }

    private Problem makeProblem(long id, String slug, Difficulty difficulty) {
        return new Problem(
                id,
                slug,
                slug,
                difficulty,
                1000,
                "desc",
                List.of("1 <= n <= 10"),
                "public class Solution {}",
                1000,
                262144,
                ComparisonPolicy.EXACT,
                true,
                Optional.of(1L),
                List.of(ARRAYS),
                NOW,
                NOW,
                Optional.empty());
    }

    private UserTopicStatsRepositoryPort topicStatsRepo(List<UserTopicStats> stats) {
        return new UserTopicStatsRepositoryPort() {
            @Override
            public Optional<UserTopicStats> findByUserIdAndTopicId(long userId, long topicId) {
                return Optional.empty();
            }

            @Override
            public UserTopicStats save(UserTopicStats item) {
                return item;
            }

            @Override
            public List<UserTopicStats> findByUserIdOrderByStreakDesc(long userId) {
                return stats;
            }
        };
    }

    private UserProgressRepositoryPort progressRepo(List<UserProblemProgress> items) {
        return new UserProgressRepositoryPort() {
            @Override
            public Optional<UserProblemProgress> findByUserIdAndProblemId(
                    long userId, long problemId) {
                return Optional.empty();
            }

            @Override
            public UserProblemProgress save(UserProblemProgress progress) {
                return progress;
            }

            @Override
            public List<UserProblemProgress> findByUserId(long userId) {
                return items;
            }

            @Override
            public int countSolvedByUserId(long userId) {
                return (int) items.stream().filter(UserProblemProgress::isSolved).count();
            }
        };
    }

    private TopicRepositoryPort topicRepo() {
        return new FakeTopicRepo();
    }

    private ProblemRepositoryPort problemRepo(List<Problem> problems) {
        return new FakeProblemRepo(problems);
    }

    private static final class FakeTopicRepo implements TopicRepositoryPort {
        @Override
        public Topic save(Topic topic) {
            return topic;
        }

        @Override
        public Optional<Topic> findById(long id) {
            return Optional.of(ARRAYS);
        }

        @Override
        public Optional<Topic> findByCodeIgnoreCase(String code) {
            return Optional.of(ARRAYS);
        }

        @Override
        public List<Topic> findAllByCodeIn(java.util.Collection<String> codes) {
            return List.of(ARRAYS);
        }

        @Override
        public List<Topic> findAllOrderByCode() {
            return List.of(ARRAYS);
        }

        @Override
        public boolean existsByCodeIgnoreCase(String code) {
            return true;
        }

        @Override
        public long count() {
            return 1L;
        }
    }

    private static final class FakeProblemRepo implements ProblemRepositoryPort {
        private final List<Problem> problems;

        private FakeProblemRepo(List<Problem> problems) {
            this.problems = problems;
        }

        @Override
        public Problem save(Problem problem) {
            return problem;
        }

        @Override
        public Optional<Problem> findById(long id) {
            return Optional.empty();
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
            return new PageSlice<>(problems, 0, 20, problems.size(), 1);
        }

        @Override
        public List<Long> findMatchingIds(ProblemFilter filter) {
            return problems.stream().map(Problem::id).toList();
        }

        @Override
        public long count() {
            return problems.size();
        }
    }

    private AiCoachPort fakeCoach(boolean fail) {
        return new AiCoachPort() {
            @Override
            public AiGuidanceResult generateGuidance(CoachPromptContext context) {
                throw new AiProviderUnavailableException("unused");
            }

            @Override
            public AiCodeReviewResult generateCodeReview(CodeReviewPromptContext context) {
                throw new AiProviderUnavailableException("unused");
            }

            @Override
            public String generateRoadmapSummary(List<TopicRecommendation> recommendations) {
                if (fail) {
                    throw new AiProviderUnavailableException("offline");
                }
                return "Focus on Arrays first.";
            }
        };
    }

    private AiRuntimeControlPort fakeRuntime(boolean enabled) {
        return new AiRuntimeControlPort() {
            @Override
            public boolean isAiEnabled() {
                return enabled;
            }

            @Override
            public void setAiEnabled(boolean nextEnabled) {}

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
