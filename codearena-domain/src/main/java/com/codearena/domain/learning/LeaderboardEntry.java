package com.codearena.domain.learning;

public record LeaderboardEntry(
        int rank, long userId, String username, int rating, int problemsSolved) {}
