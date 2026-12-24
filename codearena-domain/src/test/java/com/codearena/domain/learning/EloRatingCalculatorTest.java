package com.codearena.domain.learning;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.domain.learning.EloRatingCalculator.EloCalculationInput;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class EloRatingCalculatorTest {

    private final EloRatingCalculator calculator = new EloRatingCalculator();

    @Test
    void computesProvisionalAndEstablishedKFactorDeltas() {
        // Given
        EloCalculationInput provisional =
                new EloCalculationInput(1200, 1200, 0, 0, Optional.empty());
        EloCalculationInput established =
                new EloCalculationInput(1200, 1200, 10, 0, Optional.empty());

        // When / Then
        assertThat(calculator.calculateDelta(provisional)).isEqualTo(20);
        assertThat(calculator.calculateDelta(established)).isEqualTo(12);
    }

    @Test
    void appliesAllFiveHintDampeningLevelsAccurately() {
        // Given / When / Then
        assertThat(deltaWithHint(0)).isEqualTo(20);
        assertThat(deltaWithHint(1)).isEqualTo(19);
        assertThat(deltaWithHint(2)).isEqualTo(17);
        assertThat(deltaWithHint(3)).isEqualTo(14);
        assertThat(deltaWithHint(4)).isEqualTo(10);
    }

    @Test
    void appliesAllThreeQualityBonusTiersAndEnforcesMinimumDeltaTwo() {
        // Given
        EloCalculationInput qNone = new EloCalculationInput(1200, 1200, 0, 0, Optional.of(74));
        EloCalculationInput qMid = new EloCalculationInput(1200, 1200, 0, 0, Optional.of(75));
        EloCalculationInput qHigh = new EloCalculationInput(1200, 1200, 0, 0, Optional.of(90));
        EloCalculationInput floor = new EloCalculationInput(3000, 800, 20, 4, Optional.of(0));

        // When / Then
        assertThat(calculator.calculateDelta(qNone)).isEqualTo(20);
        assertThat(calculator.calculateDelta(qMid)).isEqualTo(21);
        assertThat(calculator.calculateDelta(qHigh)).isEqualTo(22);
        assertThat(calculator.calculateDelta(floor)).isEqualTo(2);
    }

    private int deltaWithHint(int level) {
        return calculator.calculateDelta(
                new EloCalculationInput(1200, 1200, 0, level, Optional.empty()));
    }
}
