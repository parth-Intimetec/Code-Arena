package com.codearena.domain.learning;

import com.codearena.contracts.learning.CoachMode;
import java.util.List;

public record CoachPromptContext(
        String problemTitle,
        String problemDescription,
        List<String> topics,
        int hintLevel,
        CoachMode mode,
        String userMessage) {

    public CoachPromptContext {
        topics = List.copyOf(topics);
    }
}
