package com.codearena.contracts.problem;

public record StarterFileResponse(
        long problemId, String slug, String fileName, String starterCode) {}
