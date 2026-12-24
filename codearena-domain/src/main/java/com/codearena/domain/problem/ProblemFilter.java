package com.codearena.domain.problem;

import com.codearena.contracts.problem.Difficulty;
import java.util.Optional;

public record ProblemFilter(
        Optional<Difficulty> difficulty,
        Optional<String> topicCode,
        Optional<String> searchQuery,
        boolean includeInactive) {

    public static ProblemFilter activeOnly(
            Optional<Difficulty> difficulty,
            Optional<String> topicCode,
            Optional<String> searchQuery) {
        return new ProblemFilter(difficulty, topicCode, searchQuery, false);
    }

    public ProblemFilter asActiveOnly() {
        return new ProblemFilter(difficulty, topicCode, searchQuery, false);
    }
}
