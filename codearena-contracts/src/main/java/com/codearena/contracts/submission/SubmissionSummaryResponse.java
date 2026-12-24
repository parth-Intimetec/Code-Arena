package com.codearena.contracts.submission;

import java.time.Instant;

public record SubmissionSummaryResponse(
        long submissionId,
        long problemId,
        String problemTitle,
        SubmissionStatus status,
        int passedTestCases,
        int totalTestCases,
        int executionTimeMs,
        int memoryUsedKb,
        Instant createdAt,
        Instant completedAt) {}
