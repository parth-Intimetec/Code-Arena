package com.codearena.domain.learning;

import java.util.Optional;

public class EloRatingCalculator {

    public static final String FORMULA_VERSION = "ELO_V1";
    public static final int INITIAL_RATING = 1200;
    public static final int MIN_DELTA = 2;

    private static final int PROVISIONAL_SOLVE_LIMIT = 10;
    private static final int PROVISIONAL_K = 40;
    private static final int ESTABLISHED_K = 24;

    public int calculateDelta(EloCalculationInput input) {
        double expected = expectedScore(input.userRating(), input.problemRating());
        int kFactor =
                input.previouslySolvedCount() < PROVISIONAL_SOLVE_LIMIT
                        ? PROVISIONAL_K
                        : ESTABLISHED_K;
        double hintFactor = hintMultiplier(input.highestHintLevelUsed());
        double qualityBonus = qualityBonus(input.qualityScore());
        double raw = kFactor * (1.0 - expected) * hintFactor * (1.0 + qualityBonus);
        return Math.max(MIN_DELTA, (int) Math.round(raw));
    }

    private double expectedScore(int userRating, int problemRating) {
        double exponent = (problemRating - userRating) / 400.0;
        return 1.0 / (1.0 + Math.pow(10.0, exponent));
    }

    private double hintMultiplier(int hintLevel) {
        return switch (hintLevel) {
            case 0 -> 1.00;
            case 1 -> 0.95;
            case 2 -> 0.85;
            case 3 -> 0.70;
            default -> 0.50;
        };
    }

    private double qualityBonus(Optional<Integer> qualityScore) {
        if (qualityScore.isEmpty()) {
            return 0.00;
        }
        int score = qualityScore.get();
        if (score >= 90) {
            return 0.10;
        }
        if (score >= 75) {
            return 0.05;
        }
        return 0.00;
    }

    public record EloCalculationInput(
            int userRating,
            int problemRating,
            int previouslySolvedCount,
            int highestHintLevelUsed,
            Optional<Integer> qualityScore) {}
}
