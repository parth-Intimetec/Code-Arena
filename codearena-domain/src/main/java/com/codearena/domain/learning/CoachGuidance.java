package com.codearena.domain.learning;

import com.codearena.contracts.learning.CoachMode;
import com.codearena.contracts.learning.GuidanceSource;
import java.util.List;

public record CoachGuidance(
        long problemId,
        int hintLevel,
        CoachMode mode,
        GuidanceSource source,
        String guidanceMessage,
        List<String> guidingQuestions,
        List<String> suggestedConcepts,
        String advisoryNote) {

    public CoachGuidance {
        guidingQuestions = List.copyOf(guidingQuestions);
        suggestedConcepts = List.copyOf(suggestedConcepts);
    }
}
