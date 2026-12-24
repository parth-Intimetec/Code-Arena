package com.codearena.domain.submission;

import com.codearena.contracts.submission.SubmissionStatus;
import java.util.List;
import java.util.Optional;

public record ExecutionOutcome(
        SubmissionStatus finalStatus,
        int passedTestCases,
        int totalTestCases,
        int maxExecutionTimeMs,
        int maxMemoryUsedKb,
        Optional<String> compilerOutput,
        List<TestCaseExecutionResult> testCaseResults) {

    public ExecutionOutcome {
        testCaseResults = List.copyOf(testCaseResults);
    }
}
