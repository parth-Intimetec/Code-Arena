package com.codearena.domain.learning;

import java.time.Instant;
import java.util.Optional;

public record UserProblemProgress(
        long userId,
        long problemId,
        int attemptsCount,
        Optional<Instant> firstAcceptedAt,
        Optional<Integer> bestTimeMs,
        Optional<Integer> bestQualityScore,
        int highestHintLevelUsed,
        Instant lastAttemptedAt) {

    public static UserProblemProgress empty(long userId, long problemId, Instant now) {
        return new UserProblemProgress(
                userId, problemId, 0, Optional.empty(), Optional.empty(), Optional.empty(), 0, now);
    }

    public boolean isSolved() {
        return firstAcceptedAt.isPresent();
    }

    public UserProblemProgress recordHintLevel(int hintLevel, Instant now) {
        if (isSolved() || hintLevel <= highestHintLevelUsed) {
            return this;
        }
        return new UserProblemProgress(
                userId,
                problemId,
                attemptsCount,
                firstAcceptedAt,
                bestTimeMs,
                bestQualityScore,
                Math.min(4, hintLevel),
                now);
    }

    public UserProblemProgress recordAttempt(AttemptUpdate update) {
        Optional<Instant> nextAccepted =
                update.accepted() && firstAcceptedAt.isEmpty()
                        ? Optional.of(update.now())
                        : firstAcceptedAt;
        Optional<Integer> nextBestTime =
                update.accepted() ? minOptional(bestTimeMs, update.executionTimeMs()) : bestTimeMs;
        Optional<Integer> nextBestQuality = maxOptional(bestQualityScore, update.qualityScore());
        return new UserProblemProgress(
                userId,
                problemId,
                attemptsCount + 1,
                nextAccepted,
                nextBestTime,
                nextBestQuality,
                highestHintLevelUsed,
                update.now());
    }

    private Optional<Integer> minOptional(Optional<Integer> current, int candidate) {
        return current.map(existing -> Math.min(existing, candidate))
                .or(() -> Optional.of(candidate));
    }

    private Optional<Integer> maxOptional(Optional<Integer> current, Optional<Integer> candidate) {
        if (candidate.isEmpty()) {
            return current;
        }
        return current.map(existing -> Math.max(existing, candidate.get())).or(() -> candidate);
    }

    public record AttemptUpdate(
            boolean accepted, int executionTimeMs, Optional<Integer> qualityScore, Instant now) {}
}
