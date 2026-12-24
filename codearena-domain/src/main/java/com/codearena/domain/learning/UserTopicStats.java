package com.codearena.domain.learning;

import java.time.Instant;

public record UserTopicStats(
        long userId,
        long topicId,
        int attemptedProblems,
        int solvedProblems,
        int recentFailureStreak,
        Instant lastAttemptedAt) {

    public static UserTopicStats empty(long userId, long topicId, Instant now) {
        return new UserTopicStats(userId, topicId, 0, 0, 0, now);
    }

    public double acceptanceRate() {
        if (attemptedProblems == 0) {
            return 0.0;
        }
        return Math.round(((double) solvedProblems / attemptedProblems) * 1000.0) / 1000.0;
    }

    public UserTopicStats applyOutcome(TopicOutcomeUpdate update) {
        int nextAttempted = attemptedProblems + (update.firstAttemptOnProblem() ? 1 : 0);
        int nextSolved = solvedProblems + (update.firstSolveOnProblem() ? 1 : 0);
        int nextStreak = computeNextStreak(update);
        return new UserTopicStats(
                userId, topicId, nextAttempted, nextSolved, nextStreak, update.now());
    }

    private int computeNextStreak(TopicOutcomeUpdate update) {
        if (update.accepted()) {
            return 0;
        }
        if (update.logicFailure()) {
            return recentFailureStreak + 1;
        }
        return recentFailureStreak;
    }

    public record TopicOutcomeUpdate(
            boolean accepted,
            boolean logicFailure,
            boolean firstAttemptOnProblem,
            boolean firstSolveOnProblem,
            Instant now) {}
}
