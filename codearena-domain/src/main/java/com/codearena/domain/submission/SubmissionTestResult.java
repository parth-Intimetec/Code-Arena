package com.codearena.domain.submission;

import com.codearena.contracts.submission.TestCaseVerdict;
import java.util.Optional;

public record SubmissionTestResult(
        long id,
        long submissionId,
        long testCaseId,
        TestCaseVerdict verdict,
        int executionTimeMs,
        int memoryUsedKb,
        Optional<String> actualOutputExcerpt) {}
