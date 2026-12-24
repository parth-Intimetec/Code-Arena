package com.codearena.domain.problem;

import java.util.List;

public record ProblemDetail(Problem problem, List<TestCase> sampleTestCases) {

    public ProblemDetail {
        sampleTestCases = List.copyOf(sampleTestCases);
    }
}
