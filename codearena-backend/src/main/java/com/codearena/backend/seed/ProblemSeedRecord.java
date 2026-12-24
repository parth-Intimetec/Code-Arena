package com.codearena.backend.seed;

import com.codearena.contracts.problem.ComparisonPolicy;
import com.codearena.contracts.problem.Difficulty;
import java.util.List;

record ProblemSeedRecord(
        String slug,
        String title,
        Difficulty difficulty,
        Integer difficultyRating,
        List<String> topics,
        int timeLimitMs,
        int memoryLimitKb,
        ComparisonPolicy comparisonPolicy,
        String descriptionMd,
        List<String> constraints,
        String starterCode,
        String driverCode,
        List<TestCaseSeedRecord> testCases,
        List<HintSeedRecord> hints) {}
