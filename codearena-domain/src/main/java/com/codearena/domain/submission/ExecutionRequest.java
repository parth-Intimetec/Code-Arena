package com.codearena.domain.submission;

import com.codearena.contracts.problem.ComparisonPolicy;
import com.codearena.domain.problem.TestCase;
import java.util.List;
import java.util.Optional;

public record ExecutionRequest(
        long submissionId,
        String fileName,
        String sourceCode,
        int timeLimitMs,
        int memoryLimitKb,
        ComparisonPolicy comparisonPolicy,
        List<TestCase> testCases,
        Optional<String> driverCode) {

    public ExecutionRequest {
        testCases = List.copyOf(testCases);
    }
}
