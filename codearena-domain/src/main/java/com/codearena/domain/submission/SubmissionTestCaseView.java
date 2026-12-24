package com.codearena.domain.submission;

import com.codearena.contracts.problem.TestCaseVisibility;
import com.codearena.contracts.submission.TestCaseVerdict;
import java.util.Optional;

public record SubmissionTestCaseView(
        long testCaseId,
        TestCaseVisibility visibility,
        TestCaseVerdict verdict,
        int executionTimeMs,
        int memoryUsedKb,
        Optional<String> input,
        Optional<String> expectedOutput,
        Optional<String> actualOutput) {}
