package com.codearena.contracts.submission;

import java.time.Instant;
import java.util.List;

public record SubmissionResultResponse(
        long submissionId,
        long problemId,
        SubmissionStatus status,
        int passedTestCases,
        int totalTestCases,
        int executionTimeMs,
        int memoryUsedKb,
        String compilerOutput,
        List<TestCaseResultResponse> testCaseResults,
        Instant createdAt,
        Instant completedAt) {

    public SubmissionResultResponse {
        testCaseResults = List.copyOf(testCaseResults);
    }
}
