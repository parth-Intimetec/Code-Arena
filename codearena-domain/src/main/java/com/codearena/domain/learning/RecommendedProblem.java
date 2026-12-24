package com.codearena.domain.learning;

import com.codearena.contracts.problem.Difficulty;

public record RecommendedProblem(
        long problemId, String slug, String title, Difficulty difficulty) {}
