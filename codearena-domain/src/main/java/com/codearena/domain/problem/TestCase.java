package com.codearena.domain.problem;

import com.codearena.contracts.problem.TestCaseVisibility;

public record TestCase(
        long id,
        long problemId,
        TestCaseVisibility visibility,
        String input,
        String expectedOutput,
        int sortOrder,
        boolean active) {

    public boolean isSample() {
        return visibility == TestCaseVisibility.SAMPLE;
    }

    public boolean isPubliclyVisible() {
        return visibility == TestCaseVisibility.SAMPLE || visibility == TestCaseVisibility.PUBLIC;
    }
}
