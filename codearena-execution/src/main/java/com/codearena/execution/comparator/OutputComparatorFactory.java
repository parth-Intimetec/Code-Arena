package com.codearena.execution.comparator;

import com.codearena.contracts.problem.ComparisonPolicy;

public final class OutputComparatorFactory {

    private static final OutputComparator EXACT = new ExactOutputComparator();
    private static final OutputComparator TRIMMED_LINES = new TrimmedLinesOutputComparator();
    private static final OutputComparator FLOAT_TOLERANCE = new FloatToleranceOutputComparator();

    private OutputComparatorFactory() {}

    public static OutputComparator forPolicy(ComparisonPolicy policy) {
        return switch (policy) {
            case EXACT -> EXACT;
            case TRIMMED_LINES -> TRIMMED_LINES;
            case FLOAT_TOLERANCE -> FLOAT_TOLERANCE;
        };
    }
}
