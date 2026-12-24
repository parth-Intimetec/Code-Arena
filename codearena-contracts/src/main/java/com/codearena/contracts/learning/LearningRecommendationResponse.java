package com.codearena.contracts.learning;

import com.codearena.contracts.problem.Difficulty;
import java.util.List;

public record LearningRecommendationResponse(
        String topicCode,
        String topicName,
        String reason,
        List<String> suggestedConcepts,
        Difficulty recommendedDifficulty,
        List<RecommendedProblemResponse> recommendedProblems) {

    public LearningRecommendationResponse {
        suggestedConcepts = List.copyOf(suggestedConcepts);
        recommendedProblems = List.copyOf(recommendedProblems);
    }
}
