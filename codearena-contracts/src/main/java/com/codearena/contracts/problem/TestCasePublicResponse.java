package com.codearena.contracts.problem;

public record TestCasePublicResponse(
        long id,
        TestCaseVisibility visibility,
        String input,
        String expectedOutput,
        int sortOrder) {}
