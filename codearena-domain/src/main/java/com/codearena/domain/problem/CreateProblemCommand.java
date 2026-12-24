package com.codearena.domain.problem;

import com.codearena.contracts.problem.ComparisonPolicy;
import com.codearena.contracts.problem.Difficulty;
import java.util.List;
import java.util.Optional;

public record CreateProblemCommand(
        String slug,
        String title,
        Difficulty difficulty,
        Optional<Integer> difficultyRating,
        String descriptionMd,
        List<String> constraints,
        String starterCode,
        int timeLimitMs,
        int memoryLimitKb,
        ComparisonPolicy comparisonPolicy,
        List<String> topicCodes,
        Optional<String> driverCode) {}
