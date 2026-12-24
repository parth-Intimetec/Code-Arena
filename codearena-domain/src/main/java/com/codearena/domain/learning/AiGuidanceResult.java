package com.codearena.domain.learning;

import java.util.List;

public record AiGuidanceResult(
        String guidanceMessage, List<String> guidingQuestions, List<String> suggestedConcepts) {

    public AiGuidanceResult {
        guidingQuestions = List.copyOf(guidingQuestions);
        suggestedConcepts = List.copyOf(suggestedConcepts);
    }
}
