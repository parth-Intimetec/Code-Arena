package com.codearena.domain.problem;

import com.codearena.contracts.problem.ComparisonPolicy;
import com.codearena.contracts.problem.Difficulty;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public record Problem(
        long id,
        String slug,
        String title,
        Difficulty difficulty,
        int difficultyRating,
        String descriptionMd,
        List<String> constraints,
        String starterCode,
        int timeLimitMs,
        int memoryLimitKb,
        ComparisonPolicy comparisonPolicy,
        boolean active,
        Optional<Long> createdBy,
        List<Topic> topics,
        Instant createdAt,
        Instant updatedAt,
        Optional<String> driverCode) {

    public Problem {
        constraints = List.copyOf(constraints);
        topics = List.copyOf(topics);
    }

    public Problem activate(Instant now) {
        return copyWithActive(true, now);
    }

    public Problem deactivate(Instant now) {
        return copyWithActive(false, now);
    }

    private Problem copyWithActive(boolean nextActive, Instant now) {
        return new Problem(
                id,
                slug,
                title,
                difficulty,
                difficultyRating,
                descriptionMd,
                constraints,
                starterCode,
                timeLimitMs,
                memoryLimitKb,
                comparisonPolicy,
                nextActive,
                createdBy,
                topics,
                createdAt,
                now,
                driverCode);
    }

    public Problem applyUpdate(UpdatedProblemFields fields, Instant now) {
        return new Problem(
                id,
                slug,
                fields.title(),
                fields.difficulty(),
                fields.difficultyRating(),
                fields.descriptionMd(),
                fields.constraints(),
                fields.starterCode(),
                fields.timeLimitMs(),
                fields.memoryLimitKb(),
                fields.comparisonPolicy(),
                active,
                createdBy,
                fields.topics(),
                createdAt,
                now,
                fields.driverCode().isPresent() ? fields.driverCode() : driverCode);
    }

    public record UpdatedProblemFields(
            String title,
            Difficulty difficulty,
            int difficultyRating,
            String descriptionMd,
            List<String> constraints,
            String starterCode,
            int timeLimitMs,
            int memoryLimitKb,
            ComparisonPolicy comparisonPolicy,
            List<Topic> topics,
            Optional<String> driverCode) {}
}
