package com.codearena.contracts.problem;

import java.util.List;

public record ProblemDetailResponse(
        long id,
        String slug,
        String title,
        Difficulty difficulty,
        int difficultyRating,
        String descriptionMd,
        List<String> constraints,
        List<TopicResponse> topics,
        List<TestCasePublicResponse> sampleTestCases,
        int timeLimitMs,
        int memoryLimitKb,
        ComparisonPolicy comparisonPolicy,
        String starterCode) {

    public ProblemDetailResponse {
        constraints = List.copyOf(constraints);
        topics = List.copyOf(topics);
        sampleTestCases = List.copyOf(sampleTestCases);
    }
}
