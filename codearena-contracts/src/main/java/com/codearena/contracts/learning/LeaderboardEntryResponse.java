package com.codearena.contracts.learning;

public record LeaderboardEntryResponse(
        int rank, long userId, String username, int rating, int problemsSolved) {}
