package com.codearena.contracts.submission;

import com.codearena.contracts.problem.TestCaseVisibility;

public record TestCaseResultResponse(
        long testCaseId,
        TestCaseVisibility visibility,
        TestCaseVerdict verdict,
        int executionTimeMs,
        int memoryUsedKb,
        String input,
        String expectedOutput,
        String actualOutput) {}
