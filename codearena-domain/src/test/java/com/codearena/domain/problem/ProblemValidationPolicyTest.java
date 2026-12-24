package com.codearena.domain.problem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.contracts.problem.Difficulty;
import com.codearena.domain.exception.DomainValidationException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ProblemValidationPolicyTest {

    private final ProblemValidationPolicy policy = new ProblemValidationPolicy();

    @Test
    void resolvesDefaultAndExplicitDifficultyRatingsWithinBounds() {
        // Given / When / Then
        assertThat(policy.resolveDifficultyRating(Difficulty.EASY, Optional.empty()))
                .isEqualTo(1000);
        assertThat(policy.resolveDifficultyRating(Difficulty.MEDIUM, Optional.empty()))
                .isEqualTo(1400);
        assertThat(policy.resolveDifficultyRating(Difficulty.HARD, Optional.empty()))
                .isEqualTo(1800);
        assertThat(policy.resolveDifficultyRating(Difficulty.HARD, Optional.of(2200)))
                .isEqualTo(2200);
        assertThatThrownBy(() -> policy.resolveDifficultyRating(Difficulty.EASY, Optional.of(399)))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.resolveDifficultyRating(Difficulty.HARD, Optional.of(3501)))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void normalizesAndValidatesSlugsAndTopicCodes() {
        // Given / When / Then
        assertThat(policy.normalizeSlug("  Warehouse-Crate-Pair "))
                .isEqualTo("warehouse-crate-pair");
        assertThat(policy.normalizeTopicCode("SLIDING_WINDOW")).isEqualTo("sliding_window");
        assertThat(policy.normalizeTopicCode("Two-Pointers")).isEqualTo("two-pointers");
        assertThatThrownBy(() -> policy.normalizeSlug("ab"))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.normalizeSlug("bad slug!"))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.normalizeTopicCode("bad topic!"))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void validatesLimitsConstraintsAndStarterCodeContract() {
        // Given / When / Then
        policy.validateLimits(200, 65_536);
        policy.validateLimits(10_000, 524_288);
        assertThatThrownBy(() -> policy.validateLimits(199, 262_144))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.validateLimits(2000, 32_768))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.validateConstraints(List.of()))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.validateStarterCode("class Helper {}"))
                .isInstanceOf(DomainValidationException.class);
        policy.validateStarterCode(
                "public class Solution { public static void main(String[] a) {} }");
        policy.validateStarterCode("class Solution { int solve(int x) { return x; } }");
    }

    @Test
    void validatesHintLevelsStrictlyOneToFourAndSortOrders() {
        // Given
        List<UpsertHintCommand> valid =
                List.of(
                        new UpsertHintCommand(1, "First clue"),
                        new UpsertHintCommand(4, "Full outline"));
        List<UpsertHintCommand> duplicate =
                List.of(new UpsertHintCommand(2, "Clue A"), new UpsertHintCommand(2, "Clue B"));

        // When / Then
        policy.validateHintBatch(valid);
        assertThatThrownBy(() -> policy.validateHintBatch(List.of()))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.validateHintBatch(duplicate))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.validateHintBatch(List.of(new UpsertHintCommand(0, "bad"))))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.validateHintBatch(List.of(new UpsertHintCommand(5, "bad"))))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.validateSortOrder(0))
                .isInstanceOf(DomainValidationException.class);
    }
}
