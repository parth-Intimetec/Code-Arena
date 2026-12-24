package com.codearena.domain.learning;

import java.time.Instant;

public record RatingHistoryEntry(
        long id,
        long userId,
        long submissionId,
        int oldRating,
        int newRating,
        int delta,
        String formulaVersion,
        Instant createdAt) {}
