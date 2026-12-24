package com.codearena.contracts.learning;

import com.codearena.contracts.problem.Difficulty;

public record RecommendedProblemResponse(
        long problemId, String slug, String title, Difficulty difficulty) {}
