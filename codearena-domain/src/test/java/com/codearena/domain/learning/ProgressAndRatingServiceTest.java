package com.codearena.domain.learning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.identity.UserStatus;
import com.codearena.contracts.problem.ComparisonPolicy;
import com.codearena.contracts.problem.Difficulty;
import com.codearena.contracts.submission.ProgrammingLanguage;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.identity.User;
import com.codearena.domain.identity.UserFilter;
import com.codearena.domain.port.LeaderboardRepositoryPort;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.RatingHistoryRepositoryPort;
import com.codearena.domain.port.TopicRepositoryPort;
import com.codearena.domain.port.UserProgressRepositoryPort;
import com.codearena.domain.port.UserRepositoryPort;
import com.codearena.domain.port.UserTopicStatsRepositoryPort;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.ProblemFilter;
import com.codearena.domain.problem.Topic;
import com.codearena.domain.submission.Submission;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ProgressAndRatingServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");

    @Test
    void awardsEloStrictlyOnceOnFirstAcceptedSolveAndResetsStreak() {
        // Given
        Map<Long, User> users = seedUsers();
        List<RatingHistoryEntry> history = new ArrayList<>();
        Map<String, UserTopicStats> topicStats = new HashMap<>();
        ProgressAndRatingService service = buildService(users, history, topicStats);
        Problem problem = sampleProblem();

        // When
        recordTwoLogicFailuresWithCompileError(service, problem);
        int streakBeforeAc = topicStats.get("1:100").recentFailureStreak();
        service.recordEvaluatedSubmission(
                submission(4L, SubmissionStatus.ACCEPTED, Optional.of(95)), problem);
        int firstRating = users.get(1L).rating();
        service.recordEvaluatedSubmission(
                submission(5L, SubmissionStatus.ACCEPTED, Optional.of(100)), problem);

        // Then
        assertThat(streakBeforeAc).isEqualTo(2);
        assertThat(topicStats.get("1:100").recentFailureStreak()).isZero();
        assertThat(firstRating).isGreaterThan(1200);
        assertThat(users.get(1L).rating()).isEqualTo(firstRating);
        assertThat(history).hasSize(1);
    }

    @Test
    void enforcesOwnershipOnProgressRead() {
        // Given
        ProgressAndRatingService service =
                buildService(seedUsers(), new ArrayList<>(), new HashMap<>());
        AuthenticatedActor bob = new AuthenticatedActor(2L, "bob", UserRole.LEARNER);
        AuthenticatedActor admin = new AuthenticatedActor(9L, "admin", UserRole.ADMIN);

        // When / Then
        assertThatThrownBy(() -> service.getUserProgress(bob, 1L))
                .isInstanceOf(AccessDeniedDomainException.class);
        assertThat(service.getUserProgress(admin, 1L).username()).isEqualTo("alice");
    }

    private void recordTwoLogicFailuresWithCompileError(
            ProgressAndRatingService service, Problem problem) {
        service.recordEvaluatedSubmission(
                submission(1L, SubmissionStatus.WRONG_ANSWER, Optional.empty()), problem);
        service.recordEvaluatedSubmission(
                submission(2L, SubmissionStatus.COMPILATION_ERROR, Optional.empty()), problem);
        service.recordEvaluatedSubmission(
                submission(3L, SubmissionStatus.WRONG_ANSWER, Optional.empty()), problem);
    }

    private Map<Long, User> seedUsers() {
        Map<Long, User> users = new HashMap<>();
        users.put(
                1L,
                new User(
                        1L,
                        "alice",
                        "a@e.com",
                        "h",
                        UserRole.LEARNER,
                        UserStatus.ACTIVE,
                        1200,
                        NOW,
                        NOW));
        return users;
    }

    private ProgressAndRatingService buildService(
            Map<Long, User> users,
            List<RatingHistoryEntry> history,
            Map<String, UserTopicStats> topicStats) {
        Map<String, UserProblemProgress> progress = new HashMap<>();
        Topic topic = new Topic(100L, "arrays", "Arrays", "Indexed sequences");
        ProgressServiceDependencies deps =
                new ProgressServiceDependencies(
                        new MapUserRepo(users),
                        new MapProgressRepo(progress),
                        new MapTopicStatsRepo(topicStats),
                        new ListRatingRepo(history),
                        new StubLeaderboardRepo(),
                        new SingleProblemRepo(sampleProblem()),
                        new SingleTopicRepo(topic),
                        new EloRatingCalculator(),
                        new RecommendationPolicy(),
                        () -> NOW);
        return new ProgressAndRatingService(deps);
    }

    private Submission submission(long id, SubmissionStatus status, Optional<Integer> quality) {
        return new Submission(
                id,
                1L,
                10L,
                ProgrammingLanguage.JAVA,
                "Solution.java",
                "src",
                "sha",
                status,
                5,
                5,
                10,
                0,
                Optional.empty(),
                quality,
                NOW,
                Optional.of(NOW));
    }

    private Problem sampleProblem() {
        Topic t = new Topic(100L, "arrays", "Arrays", "Indexed sequences");
        return new Problem(
                10L,
                "crate",
                "Crate",
                Difficulty.MEDIUM,
                1400,
                "d",
                List.of("c"),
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

    private record MapUserRepo(Map<Long, User> users) implements UserRepositoryPort {
        @Override
        public User save(User u) {
            users.put(u.id(), u);
            return u;
        }

        @Override
        public Optional<User> findById(long id) {
            return Optional.ofNullable(users.get(id));
        }

        @Override
        public Optional<User> findByUsernameIgnoreCase(String s) {
            return Optional.empty();
        }

        @Override
        public Optional<User> findByEmailIgnoreCase(String s) {
            return Optional.empty();
        }

        @Override
        public boolean existsByUsernameIgnoreCase(String s) {
            return false;
        }

        @Override
        public boolean existsByEmailIgnoreCase(String s) {
            return false;
        }

        @Override
        public PageSlice<User> findAll(UserFilter f, PageRequest p) {
            return new PageSlice<>(List.of(), 0, 20, 0, 0);
        }
    }

    private record MapProgressRepo(Map<String, UserProblemProgress> map)
            implements UserProgressRepositoryPort {
        @Override
        public Optional<UserProblemProgress> findByUserIdAndProblemId(long u, long p) {
            return Optional.ofNullable(map.get(u + ":" + p));
        }

        @Override
        public UserProblemProgress save(UserProblemProgress pr) {
            map.put(pr.userId() + ":" + pr.problemId(), pr);
            return pr;
        }

        @Override
        public List<UserProblemProgress> findByUserId(long u) {
            return List.copyOf(map.values());
        }

        @Override
        public int countSolvedByUserId(long u) {
            return (int) map.values().stream().filter(UserProblemProgress::isSolved).count();
        }
    }

    private record MapTopicStatsRepo(Map<String, UserTopicStats> map)
            implements UserTopicStatsRepositoryPort {
        @Override
        public Optional<UserTopicStats> findByUserIdAndTopicId(long u, long t) {
            return Optional.ofNullable(map.get(u + ":" + t));
        }

        @Override
        public UserTopicStats save(UserTopicStats s) {
            map.put(s.userId() + ":" + s.topicId(), s);
            return s;
        }

        @Override
        public List<UserTopicStats> findByUserIdOrderByStreakDesc(long u) {
            return List.copyOf(map.values());
        }
    }

    private record ListRatingRepo(List<RatingHistoryEntry> list)
            implements RatingHistoryRepositoryPort {
        @Override
        public RatingHistoryEntry save(RatingHistoryEntry e) {
            list.add(e);
            return e;
        }

        @Override
        public boolean existsBySubmissionId(long id) {
            return list.stream().anyMatch(e -> e.submissionId() == id);
        }

        @Override
        public List<RatingHistoryEntry> findByUserIdOrderByCreatedAtDesc(long u) {
            return List.copyOf(list);
        }
    }

    private static final class StubLeaderboardRepo implements LeaderboardRepositoryPort {
        @Override
        public PageSlice<LeaderboardEntry> findLeaderboard(PageRequest p) {
            return new PageSlice<>(List.of(), 0, 20, 0, 0);
        }

        @Override
        public int findUserRank(long u) {
            return 1;
        }
    }

    private record SingleProblemRepo(Problem p) implements ProblemRepositoryPort {
        @Override
        public Problem save(Problem pr) {
            return pr;
        }

        @Override
        public Optional<Problem> findById(long id) {
            return id == p.id() ? Optional.of(p) : Optional.empty();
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
        public PageSlice<Problem> findAll(ProblemFilter f, PageRequest pr) {
            return new PageSlice<>(List.of(p), 0, 20, 1, 1);
        }

        @Override
        public List<Long> findMatchingIds(ProblemFilter f) {
            return List.of(p.id());
        }

        @Override
        public long count() {
            return 1L;
        }
    }

    private record SingleTopicRepo(Topic t) implements TopicRepositoryPort {
        @Override
        public Topic save(Topic topic) {
            return topic;
        }

        @Override
        public Optional<Topic> findById(long id) {
            return Optional.of(t);
        }

        @Override
        public Optional<Topic> findByCodeIgnoreCase(String s) {
            return Optional.of(t);
        }

        @Override
        public List<Topic> findAllByCodeIn(Collection<String> c) {
            return List.of(t);
        }

        @Override
        public List<Topic> findAllOrderByCode() {
            return List.of(t);
        }

        @Override
        public boolean existsByCodeIgnoreCase(String s) {
            return true;
        }

        @Override
        public long count() {
            return 1L;
        }
    }
}
