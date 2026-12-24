package com.codearena.domain.learning;

import com.codearena.contracts.problem.Difficulty;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.ResourceNotFoundException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.identity.User;
import com.codearena.domain.learning.EloRatingCalculator.EloCalculationInput;
import com.codearena.domain.learning.UserProblemProgress.AttemptUpdate;
import com.codearena.domain.learning.UserTopicStats.TopicOutcomeUpdate;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.Topic;
import com.codearena.domain.submission.Submission;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class ProgressAndRatingService {

    private final ProgressServiceDependencies deps;

    public ProgressAndRatingService(ProgressServiceDependencies deps) {
        this.deps = deps;
    }

    public void recordEvaluatedSubmission(Submission submission, Problem problem) {
        if (!submission.isTerminal() || submission.status() == SubmissionStatus.INTERNAL_ERROR) {
            return;
        }
        Instant now = deps.clockPort().now();
        UserProblemProgress previous = loadOrInitProgress(submission.userId(), problem.id(), now);
        boolean accepted = submission.status() == SubmissionStatus.ACCEPTED;
        boolean firstAttempt = previous.attemptsCount() == 0;
        boolean firstSolve = accepted && !previous.isSolved();
        int previouslySolved =
                firstSolve ? deps.progressRepository().countSolvedByUserId(submission.userId()) : 0;

        AttemptUpdate attempt =
                new AttemptUpdate(
                        accepted, submission.executionTimeMs(), submission.qualityScore(), now);
        UserProblemProgress updated =
                deps.progressRepository().save(previous.recordAttempt(attempt));
        updateTopics(problem, submission, new TopicFlags(firstAttempt, firstSolve, now));
        if (firstSolve) {
            applyFirstSolveElo(
                    submission,
                    problem,
                    new EloContext(updated.highestHintLevelUsed(), previouslySolved, now));
        }
    }

    public UserProgressView getUserProgress(AuthenticatedActor actor, long targetUserId) {
        requireSelfOrAdmin(actor, targetUserId);
        User user = requireUser(targetUserId);
        List<UserProblemProgress> allProgress =
                deps.progressRepository().findByUserId(targetUserId);
        int totalAttempted = allProgress.size();
        int totalSolved = (int) allProgress.stream().filter(UserProblemProgress::isSolved).count();
        double rate = totalAttempted == 0 ? 0.0 : roundThree((double) totalSolved / totalAttempted);
        int rank = deps.leaderboardRepository().findUserRank(targetUserId);
        return new UserProgressView(
                user.id(),
                user.username(),
                user.rating(),
                rank,
                totalAttempted,
                totalSolved,
                rate,
                computeBreakdown(allProgress),
                buildTopicPerformance(targetUserId));
    }

    public PageSlice<LeaderboardEntry> getLeaderboard(PageRequest pageRequest) {
        return deps.leaderboardRepository().findLeaderboard(pageRequest);
    }

    private void updateTopics(Problem problem, Submission submission, TopicFlags flags) {
        boolean accepted = submission.status() == SubmissionStatus.ACCEPTED;
        boolean logicFailure = deps.recommendationPolicy().isLogicFailure(submission.status());
        TopicOutcomeUpdate update =
                new TopicOutcomeUpdate(
                        accepted,
                        logicFailure,
                        flags.firstAttempt(),
                        flags.firstSolve(),
                        flags.now());
        for (Topic topic : problem.topics()) {
            UserTopicStats current =
                    deps.topicStatsRepository()
                            .findByUserIdAndTopicId(submission.userId(), topic.id())
                            .orElseGet(() ->
                                    UserTopicStats.empty(
                                            submission.userId(), topic.id(), flags.now()));
            deps.topicStatsRepository().save(current.applyOutcome(update));
        }
    }

    private void applyFirstSolveElo(Submission submission, Problem problem, EloContext ctx) {
        if (deps.ratingHistoryRepository().existsBySubmissionId(submission.id())) {
            return;
        }
        User user = requireUser(submission.userId());
        int delta = computeEloDelta(user, problem, submission, ctx);
        int nextRating = user.rating() + delta;
        deps.userRepository().save(user.withRating(nextRating, ctx.now()));
        deps.ratingHistoryRepository()
                .save(
                        new RatingHistoryEntry(
                                0L,
                                user.id(),
                                submission.id(),
                                user.rating(),
                                nextRating,
                                delta,
                                EloRatingCalculator.FORMULA_VERSION,
                                ctx.now()));
    }

    private int computeEloDelta(User user, Problem problem, Submission submission, EloContext ctx) {
        EloCalculationInput input =
                new EloCalculationInput(
                        user.rating(),
                        problem.difficultyRating(),
                        ctx.previouslySolved(),
                        ctx.hintLevel(),
                        submission.qualityScore());
        return deps.eloCalculator().calculateDelta(input);
    }

    private DifficultyBreakdown computeBreakdown(List<UserProblemProgress> progressList) {
        int easy = 0;
        int medium = 0;
        int hard = 0;
        for (UserProblemProgress progress : progressList) {
            if (!progress.isSolved()) {
                continue;
            }
            Difficulty diff =
                    deps.problemRepository()
                            .findById(progress.problemId())
                            .map(Problem::difficulty)
                            .orElse(Difficulty.EASY);
            if (diff == Difficulty.EASY) {
                easy++;
            } else if (diff == Difficulty.MEDIUM) {
                medium++;
            } else {
                hard++;
            }
        }
        return new DifficultyBreakdown(easy, medium, hard);
    }

    private List<TopicPerformance> buildTopicPerformance(long userId) {
        Map<Long, Topic> topicsById =
                deps.topicRepository().findAllOrderByCode().stream()
                        .collect(Collectors.toMap(Topic::id, Function.identity()));
        return deps.topicStatsRepository().findByUserIdOrderByStreakDesc(userId).stream()
                .filter(s -> topicsById.containsKey(s.topicId()))
                .map(s -> toTopicPerformance(s, topicsById.get(s.topicId())))
                .toList();
    }

    private TopicPerformance toTopicPerformance(UserTopicStats stats, Topic topic) {
        return new TopicPerformance(
                topic.code(),
                topic.name(),
                stats.attemptedProblems(),
                stats.solvedProblems(),
                stats.acceptanceRate(),
                stats.recentFailureStreak());
    }

    private UserProblemProgress loadOrInitProgress(long userId, long problemId, Instant now) {
        return deps.progressRepository()
                .findByUserIdAndProblemId(userId, problemId)
                .orElseGet(() -> UserProblemProgress.empty(userId, problemId, now));
    }

    private User requireUser(long userId) {
        return deps.userRepository()
                .findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    }

    private void requireSelfOrAdmin(AuthenticatedActor actor, long targetUserId) {
        if (!actor.isAdmin() && actor.userId() != targetUserId) {
            throw new AccessDeniedDomainException(
                    "You do not have permission to view this progress");
        }
    }

    private double roundThree(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    private record TopicFlags(boolean firstAttempt, boolean firstSolve, Instant now) {}

    private record EloContext(int hintLevel, int previouslySolved, Instant now) {}
}
