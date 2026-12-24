package com.codearena.contracts.learning;

import java.util.List;

public record CoachGuidanceResponse(
        long problemId,
        int hintLevel,
        CoachMode mode,
        GuidanceSource source,
        String guidanceMessage,
        List<String> guidingQuestions,
        List<String> suggestedConcepts,
        String advisoryNote) {

    public CoachGuidanceResponse {
        guidingQuestions = List.copyOf(guidingQuestions);
        suggestedConcepts = List.copyOf(suggestedConcepts);
    }
}
