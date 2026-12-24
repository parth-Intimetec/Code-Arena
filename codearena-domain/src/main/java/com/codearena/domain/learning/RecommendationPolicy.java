package com.codearena.domain.learning;

import com.codearena.contracts.problem.Difficulty;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.domain.problem.Problem;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

public class RecommendationPolicy {

    private static final int WEAK_STREAK_THRESHOLD = 2;
    private static final double LOW_ACCEPTANCE_THRESHOLD = 0.50;
    private static final double HIGH_ACCEPTANCE_THRESHOLD = 0.80;

    public boolean isLogicFailure(SubmissionStatus status) {
        return status == SubmissionStatus.WRONG_ANSWER
                || status == SubmissionStatus.TIME_LIMIT_EXCEEDED
                || status == SubmissionStatus.MEMORY_LIMIT_EXCEEDED
                || status == SubmissionStatus.RUNTIME_ERROR;
    }

    public boolean isWeakTopic(UserTopicStats stats) {
        return stats.recentFailureStreak() >= WEAK_STREAK_THRESHOLD;
    }

    public Difficulty suggestDifficulty(UserTopicStats stats) {
        if (stats.solvedProblems() == 0 || stats.acceptanceRate() < LOW_ACCEPTANCE_THRESHOLD) {
            return Difficulty.EASY;
        }
        if (stats.solvedProblems() < 3 || stats.acceptanceRate() < HIGH_ACCEPTANCE_THRESHOLD) {
            return Difficulty.MEDIUM;
        }
        return Difficulty.HARD;
    }

    public List<RecommendedProblem> selectUnsolvedProblems(
            List<Problem> candidates, Set<Long> solvedIds, Difficulty preferred, int limit) {
        return candidates.stream()
                .filter(Problem::active)
                .filter(p -> !solvedIds.contains(p.id()))
                .sorted(
                        Comparator.comparingInt((Problem p) -> p.difficulty() == preferred ? 0 : 1)
                                .thenComparingInt(Problem::difficultyRating)
                                .thenComparingLong(Problem::id))
                .limit(limit)
                .map(p -> new RecommendedProblem(p.id(), p.slug(), p.title(), p.difficulty()))
                .toList();
    }
}
