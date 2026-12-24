package com.codearena.contracts.problem;

import java.util.List;

public record ProblemSummaryResponse(
        long id,
        String slug,
        String title,
        Difficulty difficulty,
        int difficultyRating,
        List<TopicResponse> topics,
        boolean active) {

    public ProblemSummaryResponse {
        topics = List.copyOf(topics);
    }
}
