package com.codearena.domain.learning;

import com.codearena.contracts.problem.Difficulty;
import java.util.List;

public record TopicRecommendation(
        String topicCode,
        String topicName,
        String reason,
        List<String> suggestedConcepts,
        Difficulty recommendedDifficulty,
        List<RecommendedProblem> recommendedProblems) {

    public TopicRecommendation {
        suggestedConcepts = List.copyOf(suggestedConcepts);
        recommendedProblems = List.copyOf(recommendedProblems);
    }
}
