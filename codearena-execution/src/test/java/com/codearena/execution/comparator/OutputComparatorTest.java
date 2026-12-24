package com.codearena.execution.comparator;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.contracts.problem.ComparisonPolicy;
import org.junit.jupiter.api.Test;

class OutputComparatorTest {

    @Test
    void exactComparatorMatchesLineEndingsOnly() {
        // Given
        OutputComparator comparator = OutputComparatorFactory.forPolicy(ComparisonPolicy.EXACT);

        // When / Then
        assertThat(comparator.matches("a\nb\n", "a\r\nb\n")).isTrue();
        assertThat(comparator.matches("a\nb\n", "a \nb\n")).isFalse();
        assertThat(comparator.matches("a\nb", "a\nb\n")).isFalse();
    }

    @Test
    void trimmedLinesComparatorIgnoresTrailingSpacesAndBlankLines() {
        // Given
        OutputComparator comparator =
                OutputComparatorFactory.forPolicy(ComparisonPolicy.TRIMMED_LINES);

        // When / Then
        assertThat(comparator.matches("1 2\n3 4", "1 2   \r\n3 4\t\n\n")).isTrue();
        assertThat(comparator.matches("1 2\n3 4", "1 2\n3 5")).isFalse();
        assertThat(comparator.matches("1 2", " 1 2")).isFalse();
    }

    @Test
    void floatToleranceComparatorUsesOneMicroEpsilon() {
        // Given
        OutputComparator comparator =
                OutputComparatorFactory.forPolicy(ComparisonPolicy.FLOAT_TOLERANCE);

        // When / Then
        assertThat(comparator.matches("3.141592 2.0", "3.1415929   2.0000005")).isTrue();
        assertThat(comparator.matches("3.141592", "3.141595")).isFalse();
        assertThat(comparator.matches("OK 1.0", "OK 1.0000001")).isTrue();
        assertThat(comparator.matches("1.0", "NaN")).isFalse();
        assertThat(comparator.matches("1.0 2.0", "1.0")).isFalse();
    }
}
