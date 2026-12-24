package com.codearena.domain.problem;

import com.codearena.contracts.problem.TestCaseVisibility;

public record CreateTestCaseCommand(
        long problemId,
        TestCaseVisibility visibility,
        String input,
        String expectedOutput,
        int sortOrder) {}
