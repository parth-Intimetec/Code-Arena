package com.codearena.domain.learning;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.contracts.problem.ComparisonPolicy;
import com.codearena.contracts.problem.Difficulty;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.domain.problem.Problem;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RecommendationPolicyTest {

    private static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");
    private final RecommendationPolicy policy = new RecommendationPolicy();

    @Test
    void distinguishesLogicFailuresFromCompilationErrors() {
        // Given / When / Then
        assertThat(policy.isLogicFailure(SubmissionStatus.WRONG_ANSWER)).isTrue();
        assertThat(policy.isLogicFailure(SubmissionStatus.TIME_LIMIT_EXCEEDED)).isTrue();
        assertThat(policy.isLogicFailure(SubmissionStatus.MEMORY_LIMIT_EXCEEDED)).isTrue();
        assertThat(policy.isLogicFailure(SubmissionStatus.RUNTIME_ERROR)).isTrue();
        assertThat(policy.isLogicFailure(SubmissionStatus.COMPILATION_ERROR)).isFalse();
        assertThat(policy.isLogicFailure(SubmissionStatus.ACCEPTED)).isFalse();
    }

    @Test
    void flagsWeakTopicOnlyAtStreakTwoOrMoreAndSelectsUnsolvedProblems() {
        // Given
        UserTopicStats singleFail = new UserTopicStats(1L, 1L, 1, 0, 1, NOW);
        UserTopicStats twoFails = new UserTopicStats(1L, 1L, 1, 0, 2, NOW);
        List<Problem> pool =
                List.of(
                        problem(1L, Difficulty.EASY, 1000),
                        problem(2L, Difficulty.MEDIUM, 1400),
                        problem(3L, Difficulty.EASY, 1050));

        // When
        List<RecommendedProblem> selected =
                policy.selectUnsolvedProblems(pool, Set.of(1L), Difficulty.EASY, 3);

        // Then
        assertThat(policy.isWeakTopic(singleFail)).isFalse();
        assertThat(policy.isWeakTopic(twoFails)).isTrue();
        assertThat(policy.suggestDifficulty(twoFails)).isEqualTo(Difficulty.EASY);
        assertThat(selected).extracting(RecommendedProblem::problemId).containsExactly(3L, 2L);
    }

    private Problem problem(long id, Difficulty difficulty, int rating) {
        return new Problem(
                id,
                "prob-" + id,
                "Prob " + id,
                difficulty,
                rating,
                "desc",
                List.of("1 <= n <= 10"),
                "public class Solution {}",
                2000,
                262_144,
                ComparisonPolicy.TRIMMED_LINES,
                true,
                Optional.empty(),
                List.of(),
                NOW,
                NOW,
                Optional.empty());
    }
}
